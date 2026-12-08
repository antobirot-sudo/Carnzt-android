import SwiftUI
import AppKit
import ServiceManagement

/// État de l'interface : ouvert ou non, onglet, alerte de tâche, activités masquées.
final class UIState: ObservableObject {
    static let shared = UIState()
    @Published var expanded = false
    @Published var tab = 0
    @Published var alert: TaskItem? = nil
    @Published var liveOpen = false
    @Published var pressing = false
    @Published var showMusic = UserDefaults.standard.object(forKey: "showMusic") as? Bool ?? true { didSet { UserDefaults.standard.set(showMusic, forKey: "showMusic") } }
    @Published var showTimer = UserDefaults.standard.object(forKey: "showTimer") as? Bool ?? true { didSet { UserDefaults.standard.set(showTimer, forKey: "showTimer") } }
    @Published var showChrono = UserDefaults.standard.object(forKey: "showChrono") as? Bool ?? true { didSet { UserDefaults.standard.set(showChrono, forKey: "showChrono") } }
    /// zone cliquable actuelle (coordonnées de la fenêtre, origine en haut à gauche)
    var hitRect: CGRect = .zero
}

final class IslandPanel: NSPanel {
    override var canBecomeKey: Bool { true }
    override var canBecomeMain: Bool { false }
}

@main
final class AppDelegate: NSObject, NSApplicationDelegate {
    var panel: IslandPanel!
    let store = Store.shared
    let ui = UIState.shared
    var server: LinkServer!
    var statusItem: NSStatusItem?
    var poll: Timer?
    var alarms: Timer?
    var alerted = Set<String>()
    var snoozed: [String: Date] = [:]

    static func main() {
        let app = NSApplication.shared
        let d = AppDelegate()
        app.delegate = d
        app.setActivationPolicy(.accessory)
        app.run()
    }

    func applicationDidFinishLaunching(_ n: Notification) {
        Fonts.register()
        server = LinkServer(store: store); server.start()
        buildPanel()
        let si = NSStatusBar.system.statusItem(withLength: NSStatusItem.squareLength)
        si.button?.title = "●"
        let menu = NSMenu()
        let o = NSMenuItem(title: "Ouvrir Carnet", action: #selector(menuOpen), keyEquivalent: ""); o.target = self; menu.addItem(o)
        let c = NSMenuItem(title: "Code téléphone : \(store.code)", action: nil, keyEquivalent: ""); menu.addItem(c)
        menu.addItem(.separator())
        let q = NSMenuItem(title: "Quitter", action: #selector(menuQuit), keyEquivalent: "q"); q.target = self; menu.addItem(q)
        si.menu = menu
        statusItem = si
        NotificationCenter.default.addObserver(forName: NSApplication.didChangeScreenParametersNotification, object: nil, queue: .main) { [weak self] _ in self?.place() }
        // la fenêtre ne capte la souris que sur l'île (ou le panneau ouvert) : le reste de l'écran reste cliquable
        poll = Timer.scheduledTimer(withTimeInterval: 1.0 / 30, repeats: true) { [weak self] _ in self?.hitTest() }
        NSEvent.addGlobalMonitorForEvents(matching: [.leftMouseDown, .rightMouseDown]) { [weak self] _ in
            guard let self else { return }
            if self.ui.expanded { self.close(); return }
            self.pressBegan()
        }
        NSEvent.addGlobalMonitorForEvents(matching: [.leftMouseUp]) { [weak self] _ in self?.pressEnded() }
        // appui long détecté ici (et non par SwiftUI) : fonctionne que la fenêtre capte la souris ou non
        NSEvent.addLocalMonitorForEvents(matching: [.leftMouseDown]) { [weak self] e in
            guard let self, !self.ui.expanded else { return e }
            if e.clickCount >= 2 && self.overIsland() { self.open(); return e }
            self.pressBegan(); return e
        }
        NSEvent.addLocalMonitorForEvents(matching: [.leftMouseUp]) { [weak self] e in self?.pressEnded(); return e }
        NSEvent.addLocalMonitorForEvents(matching: .keyDown) { [weak self] e in
            if e.keyCode == 53, let self, self.ui.expanded { self.close(); return nil }
            return e
        }
        alarms = Timer.scheduledTimer(withTimeInterval: 10, repeats: true) { [weak self] _ in self?.checkAlarms() }
        checkAlarms()
    }

    func buildPanel() {
        let p = IslandPanel(contentRect: .zero, styleMask: [.borderless, .nonactivatingPanel], backing: .buffered, defer: false)
        p.isOpaque = false; p.backgroundColor = .clear; p.hasShadow = false
        p.level = .statusBar
        p.collectionBehavior = [.canJoinAllSpaces, .fullScreenAuxiliary, .stationary, .ignoresCycle]
        p.isMovable = false; p.hidesOnDeactivate = false
        p.ignoresMouseEvents = true
        let root = IslandRoot(open: { [weak self] in self?.open() }, close: { [weak self] in self?.close() })
            .environmentObject(store).environmentObject(ui)
        let host = NSHostingView(rootView: root)
        host.wantsLayer = true; host.layer?.backgroundColor = .clear
        p.contentView = host
        panel = p
        place()
        p.orderFrontRegardless()
    }

    /// Coin haut droit : de la droite jusqu'au milieu de l'écran, et un peu moins de la moitié en hauteur.
    func place() {
        guard let s = NSScreen.main ?? NSScreen.screens.first else { return }
        let v = s.visibleFrame
        let w = (s.frame.width / 2).rounded(), h = (v.height * 0.47).rounded() + 24
        panel.setFrame(NSRect(x: s.frame.maxX - w, y: v.maxY - h, width: w, height: h), display: true)
    }

    func hitTest() {
        guard let p = panel else { return }
        let m = NSEvent.mouseLocation, f = p.frame, r = ui.hitRect
        let screenRect = NSRect(x: f.minX + r.minX - 4, y: f.maxY - r.maxY - 4, width: r.width + 8, height: r.height + 8)
        let corner = NSRect(x: f.maxX - 60, y: f.maxY - 60, width: 60, height: 60)
        let inside = screenRect.contains(m) || corner.contains(m) || ui.expanded
        if p.ignoresMouseEvents == inside { p.ignoresMouseEvents = !inside }
    }

    var pressWork: DispatchWorkItem?
    func overIsland() -> Bool {
        guard let p = panel else { return false }
        let m = NSEvent.mouseLocation, f = p.frame, r = ui.hitRect
        let corner = NSRect(x: f.maxX - 60, y: f.maxY - 60, width: 60, height: 60)
        if corner.contains(m) { return true }
        return NSRect(x: f.minX + r.minX - 6, y: f.maxY - r.maxY - 6, width: r.width + 12, height: r.height + 12).contains(m)
    }
    func pressBegan() {
        guard !ui.expanded, overIsland() else { return }
        ui.pressing = true
        pressWork?.cancel()
        let w = DispatchWorkItem { [weak self] in
            guard let self, self.ui.pressing, !self.ui.expanded else { return }
            self.ui.pressing = false
            self.open()
        }
        pressWork = w
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.35, execute: w)
    }
    func pressEnded() { pressWork?.cancel(); ui.pressing = false }

    func open() {
        ui.liveOpen = false; ui.alert = nil
        NSHapticFeedbackManager.defaultPerformer.perform(.levelChange, performanceTime: .now)
        withAnimation(.spring(response: 0.52, dampingFraction: 0.78)) { ui.expanded = true }
        panel.ignoresMouseEvents = false
        NSApp.activate(ignoringOtherApps: true)
        panel.makeKeyAndOrderFront(nil)
    }

    func close() {
        withAnimation(.spring(response: 0.42, dampingFraction: 0.86)) { ui.expanded = false }
        panel.resignKey()
    }

    // ---------- tâche à l'heure : l'île s'ouvre avec la tâche ----------
    func checkAlarms() {
        let now = Date()
        let f = DateFormatter(); f.dateFormat = "HH:mm"
        let hm = f.string(from: now), k = dayKey()
        for (id, until) in snoozed where until <= now {
            snoozed[id] = nil
            if let t = store.tasks.first(where: { $0.id == id && !$0.d }) { fire(t) }
        }
        for t in store.tasks where !t.d && t.due == k && !t.time.isEmpty {
            let key = t.id + t.due + t.time
            if alerted.contains(key) { continue }
            // à l'heure pile, ou rattrapé dans les 2 minutes (Mac sorti de veille)
            if t.time == hm || (t.time < hm && minutesBetween(t.time, hm) <= 2) { alerted.insert(key); fire(t) }
            else if t.time < hm { alerted.insert(key) }
        }
    }

    private func minutesBetween(_ a: String, _ b: String) -> Int {
        func m(_ s: String) -> Int { let p = s.split(separator: ":").compactMap { Int($0) }; return p.count == 2 ? p[0] * 60 + p[1] : 0 }
        return m(b) - m(a)
    }

    @objc func menuOpen() { open() }
    @objc func menuQuit() { NSApp.terminate(nil) }

    func fire(_ t: TaskItem) {
        guard !ui.expanded else { return }
        NSSound(named: "Glass")?.play()
        withAnimation(.spring(response: 0.5, dampingFraction: 0.7)) { ui.alert = t }
        DispatchQueue.main.asyncAfter(deadline: .now() + 14) { [weak self] in
            guard let self, self.ui.alert?.id == t.id else { return }
            withAnimation(.spring(response: 0.45, dampingFraction: 0.85)) { self.ui.alert = nil }
        }
    }

    func snooze(_ t: TaskItem) { snoozed[t.id] = Date().addingTimeInterval(600) }
}

/// Raccourcis utilisés par les vues.
enum Actions {
    static var app: AppDelegate { NSApp.delegate as! AppDelegate }
    static func launchAtLogin() -> Bool { SMAppService.mainApp.status == .enabled }
    static func setLaunchAtLogin(_ on: Bool) { try? on ? SMAppService.mainApp.register() : SMAppService.mainApp.unregister() }
}
