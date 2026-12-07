import SwiftUI
import AppKit

/// L'île en haut à droite : un petit rond discret ; ce qui tourne sur le téléphone en capsule ;
/// l'alerte d'une tâche à l'heure ; et l'appli entière quand on reste appuyé dessus.
struct IslandRoot: View {
    var open: () -> Void
    var close: () -> Void
    @EnvironmentObject var store: Store
    @EnvironmentObject var ui: UIState
    @State private var pressing = false
    @State private var hover = false

    private var liveTimer: LiveTimer? { ui.showTimer && store.connected ? store.timer : nil }
    private var liveChrono: LiveChrono? { ui.showChrono && store.connected ? store.chrono : nil }
    private var liveMusic: LiveMusic? { ui.showMusic && store.connected ? store.music : nil }
    private var hasLive: Bool { liveTimer != nil || liveChrono != nil || liveMusic != nil }

    private enum Mode: Equatable { case idle, live, detail, alert, open }
    private var mode: Mode {
        if ui.expanded { return .open }
        if ui.alert != nil { return .alert }
        if hasLive { return ui.liveOpen ? .detail : .live }
        return .idle
    }

    private var radius: CGFloat {
        switch mode { case .open: return 30; case .alert: return 28; case .detail: return 26; case .live: return 18; case .idle: return 20 }
    }

    var body: some View {
        GeometryReader { geo in
            ZStack(alignment: .topTrailing) {
                Color.clear
                island(geo.size)
                    .background(GeometryReader { g in Color.clear.preference(key: HitKey.self, value: g.frame(in: .named("root"))) })
            }
            .padding(.top, 6).padding(.trailing, 10)
        }
        .coordinateSpace(name: "root")
        .onPreferenceChange(HitKey.self) { ui.hitRect = $0 }
    }

    @ViewBuilder private func island(_ size: CGSize) -> some View {
        let pw = size.width - 20, ph = size.height - 18
        ZStack(alignment: .topTrailing) {
            switch mode {
            case .open:
                PanelView(close: close).frame(width: pw, height: ph)
                    .transition(.asymmetric(insertion: .opacity.animation(.easeOut(duration: 0.25).delay(0.12)), removal: .opacity.animation(.easeIn(duration: 0.1))))
            case .alert:
                if let t = ui.alert { AlertView(task: t).transition(.opacity.combined(with: .scale(scale: 0.9, anchor: .topTrailing))) }
            case .detail:
                LiveDetail(timer: liveTimer, chrono: liveChrono, music: liveMusic).transition(.opacity.combined(with: .scale(scale: 0.92, anchor: .topTrailing)))
            case .live:
                LiveCompact(timer: liveTimer, chrono: liveChrono, music: liveMusic).transition(.opacity)
            case .idle:
                Color.clear.frame(width: hover || pressing ? 22 : 16, height: hover || pressing ? 22 : 16)
            }
        }
        .background(
            ZStack {
                if mode == .open {
                    Glass(material: .hudWindow)
                    Color.black.opacity(0.42)
                    LinearGradient(colors: [.white.opacity(0.07), .clear], startPoint: .top, endPoint: .center)
                } else {
                    Color.black
                }
            }
        )
        .clipShape(RoundedRectangle(cornerRadius: radius, style: .continuous))
        .overlay(
            RoundedRectangle(cornerRadius: radius, style: .continuous)
                .strokeBorder(LinearGradient(colors: [.white.opacity(mode == .open ? 0.22 : 0.14), .white.opacity(0.03)], startPoint: .topLeading, endPoint: .bottomTrailing), lineWidth: 1)
        )
        .shadow(color: .black.opacity(mode == .idle ? 0 : 0.35), radius: mode == .open ? 30 : 12, y: mode == .open ? 14 : 4)
        .scaleEffect(pressing && mode != .open ? 1.18 : 1, anchor: .topTrailing)
        .animation(.spring(response: 0.3, dampingFraction: 0.55), value: pressing)
        .animation(.spring(response: 0.25, dampingFraction: 0.7), value: hover)
        .animation(.spring(response: 0.5, dampingFraction: 0.78), value: mode)
        .onHover { hover = $0 }
        .contentShape(RoundedRectangle(cornerRadius: radius, style: .continuous))
        .onTapGesture {
            guard mode != .open else { return }
            if mode == .alert { withAnimation { ui.alert = nil }; return }
            if hasLive { withAnimation(.spring(response: 0.45, dampingFraction: 0.78)) { ui.liveOpen.toggle() } }
        }
        .onLongPressGesture(minimumDuration: 0.35, pressing: { p in if mode != .open { pressing = p } }) {
            pressing = false
            if mode != .open { open() }
        }
        .contextMenu { IslandMenu() }
    }
}

private struct HitKey: PreferenceKey {
    static var defaultValue: CGRect = .zero
    static func reduce(value: inout CGRect, nextValue: () -> CGRect) { value = nextValue() }
}

/// Clic droit sur l'île.
struct IslandMenu: View {
    @EnvironmentObject var store: Store
    @EnvironmentObject var ui: UIState
    var body: some View {
        Text(store.connected ? "Connecté à \(store.device)" : "Téléphone non connecté")
        Text("Code pour lier le téléphone : \(store.code)")
        Divider()
        Toggle("Afficher la musique", isOn: $ui.showMusic)
        Toggle("Afficher le minuteur", isOn: $ui.showTimer)
        Toggle("Afficher le chrono", isOn: $ui.showChrono)
        Divider()
        Button(Actions.launchAtLogin() ? "Ne plus ouvrir au démarrage" : "Ouvrir au démarrage du Mac") { Actions.setLaunchAtLogin(!Actions.launchAtLogin()) }
        Button("Quitter Carnet") { NSApp.terminate(nil) }
    }
}

// ——— Capsule compacte : ce qui tourne ———

struct LiveCompact: View {
    var timer: LiveTimer?; var chrono: LiveChrono?; var music: LiveMusic?
    @EnvironmentObject var store: Store
    var body: some View {
        TimelineView(.periodic(from: .now, by: 0.5)) { ctx in
            let now = ctx.date
            HStack(spacing: 12) {
                if let m = music {
                    HStack(spacing: 8) {
                        Art(img: store.art, size: 22, r: 6)
                        Bars(color: m.color, playing: m.playing)
                    }
                }
                if let t = timer {
                    HStack(spacing: 6) {
                        Ring(p: t.progress(now), color: K.orange, width: 2.2).frame(width: 14, height: 14)
                        Text(fmtClock(t.remaining(now))).font(.num(14, .semibold)).foregroundColor(t.done ? K.orange : .white)
                    }
                }
                if let c = chrono {
                    HStack(spacing: 6) {
                        Circle().fill(K.chrono).frame(width: 6, height: 6).opacity(c.run ? 1 : 0.4)
                        Text(fmtChrono(c.elapsed(now))).font(.num(14, .semibold)).foregroundColor(.white)
                    }
                }
            }
            .padding(.horizontal, 14).frame(height: 36)
        }
    }
}

struct Art: View {
    var img: NSImage?; var size: CGFloat; var r: CGFloat
    var body: some View {
        Group {
            if let img { Image(nsImage: img).resizable().aspectRatio(contentMode: .fill) }
            else { ZStack { Color.white.opacity(0.1); Image(systemName: "music.note").font(.system(size: size * 0.45)).foregroundColor(.white.opacity(0.6)) } }
        }.frame(width: size, height: size).clipShape(RoundedRectangle(cornerRadius: r, style: .continuous))
    }
}

// ——— Détail avec commandes (clic sur la capsule) ———

struct LiveDetail: View {
    var timer: LiveTimer?; var chrono: LiveChrono?; var music: LiveMusic?; var width: CGFloat = 320
    @EnvironmentObject var store: Store
    var body: some View {
        TimelineView(.periodic(from: .now, by: 0.5)) { ctx in
            let now = ctx.date
            VStack(alignment: .leading, spacing: 12) {
                if let m = music {
                    HStack(spacing: 12) {
                        Art(img: store.art, size: 48, r: 11)
                        VStack(alignment: .leading, spacing: 2) {
                            Text(m.title).font(.sans(14, .semibold)).foregroundColor(.white).lineLimit(1)
                            Text(m.artist.isEmpty ? m.app : m.artist).font(.sans(12)).foregroundColor(K.muted).lineLimit(1)
                        }
                        Spacer(minLength: 8)
                        Bars(color: m.color, playing: m.playing)
                    }
                    if m.dur > 0 {
                        GeometryReader { g in
                            ZStack(alignment: .leading) {
                                Capsule().fill(Color.white.opacity(0.15))
                                Capsule().fill(Color.white.opacity(0.85)).frame(width: g.size.width * CGFloat(m.position(now) / m.dur))
                            }
                        }.frame(height: 4)
                    }
                    HStack(spacing: 28) {
                        Spacer()
                        Ctl("backward.fill") { store.remote("music", "prev") }
                        Ctl(m.playing ? "pause.fill" : "play.fill", big: true) { store.remote("music", "toggle") }
                        Ctl("forward.fill") { store.remote("music", "next") }
                        Spacer()
                    }
                }
                if let t = timer {
                    LiveLine(color: K.orange, label: t.done ? "Terminé" : (t.run ? "Minuteur" : "En pause"), value: fmtClock(t.remaining(now)), p: t.progress(now)) {
                        Ctl(t.run ? "pause.fill" : "play.fill") { store.remote("timer", t.run ? "pause" : "resume") }
                        Ctl("plus") { store.remote("timer", "add", ms: 60_000) }
                        Ctl("xmark") { store.remote("timer", "stop") }
                    }
                }
                if let c = chrono {
                    LiveLine(color: K.chrono, label: c.run ? "Chrono" : "Chrono · pause", value: fmtChrono(c.elapsed(now)), p: c.elapsed(now).truncatingRemainder(dividingBy: 60) / 60) {
                        Ctl(c.run ? "pause.fill" : "play.fill") { store.remote("chrono", c.run ? "pause" : "start") }
                        Ctl("arrow.counterclockwise") { store.remote("chrono", "reset") }
                    }
                }
            }
            .padding(16).frame(width: width)
        }
    }
}

struct LiveLine<C: View>: View {
    var color: Color; var label: String; var value: String; var p: Double
    @ViewBuilder var controls: () -> C
    var body: some View {
        HStack(spacing: 12) {
            Ring(p: p, color: color, width: 3).frame(width: 30, height: 30)
            VStack(alignment: .leading, spacing: 1) {
                Text(label.uppercased()).font(.sans(10, .bold)).tracking(0.8).foregroundColor(color)
                Text(value).font(.num(20, .medium)).foregroundColor(.white)
            }
            Spacer()
            HStack(spacing: 14) { controls() }
        }
    }
}

struct Ctl: View {
    var icon: String; var big = false; var action: () -> Void
    init(_ icon: String, big: Bool = false, action: @escaping () -> Void) { self.icon = icon; self.big = big; self.action = action }
    var body: some View {
        Button(action: action) {
            Image(systemName: icon).font(.system(size: big ? 20 : 13, weight: .semibold)).foregroundColor(.white)
                .frame(width: big ? 44 : 30, height: big ? 44 : 30).background(Circle().fill(Color.white.opacity(big ? 0.14 : 0.08)))
        }.buttonStyle(Press())
    }
}

// ——— Alerte : une tâche arrive à son heure ———

struct AlertView: View {
    var task: TaskItem
    @EnvironmentObject var store: Store
    @State private var ring = false
    var body: some View {
        HStack(spacing: 14) {
            ZStack {
                Circle().fill(store.folderColor(task.f).opacity(0.22)).frame(width: 44, height: 44).scaleEffect(ring ? 1.25 : 1).opacity(ring ? 0 : 1)
                Circle().fill(store.folderColor(task.f).opacity(0.22)).frame(width: 44, height: 44)
                Image(systemName: "bell.fill").font(.system(size: 17, weight: .semibold)).foregroundColor(store.folderColor(task.f))
                    .rotationEffect(.degrees(ring ? 14 : -14), anchor: .top)
            }
            .onAppear { withAnimation(.easeInOut(duration: 0.5).repeatCount(7, autoreverses: true)) { ring = true } }
            VStack(alignment: .leading, spacing: 2) {
                Text("C’EST L’HEURE · \(task.time)").font(.sans(10, .bold)).tracking(0.8).foregroundColor(K.gold)
                Text(task.t).font(.sans(16, .semibold)).foregroundColor(.white).lineLimit(2)
                Text(task.f).font(.sans(11)).foregroundColor(K.muted)
            }
            Spacer(minLength: 10)
            Button { store.toggle(task); withAnimation(.spring()) { UIState.shared.alert = nil } } label: {
                Image(systemName: "checkmark").font(.system(size: 14, weight: .bold)).foregroundColor(.black).frame(width: 34, height: 34).background(Circle().fill(K.green))
            }.buttonStyle(Press()).help("Fait")
            Button { Actions.app.snooze(task); withAnimation(.spring()) { UIState.shared.alert = nil } } label: {
                Text("10 min").font(.sans(12, .semibold)).foregroundColor(.white).padding(.horizontal, 10).frame(height: 34).background(Capsule().fill(Color.white.opacity(0.12)))
            }.buttonStyle(Press()).help("Me le rappeler dans 10 minutes")
        }
        .padding(.horizontal, 16).padding(.vertical, 14).frame(width: 420)
    }
}
