import Foundation
import SwiftUI
import AppKit

// Même format que carnet.json sur le téléphone.
struct Folder: Hashable { var n: String; var c: String }

struct TaskItem: Identifiable, Hashable {
    var id: String; var t: String; var f: String; var due: String; var time: String; var p: Int; var d: Bool; var doneAt: Int64
    var json: [String: Any] { ["id": id, "t": t, "f": f, "due": due, "time": time, "p": p, "d": d ? 1 : 0, "doneAt": doneAt] }
}

struct NoteItem: Identifiable, Hashable {
    var id: String; var t: String; var f: String; var u: Int64; var pin: Bool; var tags: [String]; var x: String
    var json: [String: Any] { ["id": id, "t": t, "f": f, "u": u, "pin": pin ? 1 : 0, "tags": tags, "x": x] }
    var excerpt: String {
        x.split(separator: "\n").map { l -> String in
            var s = String(l)
            for p in ["### ", "## ", "# ", "- ", "• ", "* ", "[ ] ", "[x] ", "[ ]", "[x]", "! ", "> ", "= "] where s.hasPrefix(p) { s.removeFirst(p.count); break }
            return s
        }.filter { !$0.trimmingCharacters(in: .whitespaces).isEmpty }.joined(separator: " · ")
    }
}

struct Ev: Identifiable, Hashable { var id: String { "\(t)\(s)" }; var t: String; var s: Date; var e: Date; var ad: Bool }

struct LiveTimer: Equatable { var total: Double; var endAt: Date; var left: Double; var run: Bool; var done: Bool
    func remaining(_ now: Date) -> Double { run ? max(0, endAt.timeIntervalSince(now)) : left }
    func progress(_ now: Date) -> Double { total <= 0 ? 0 : min(1, max(0, remaining(now) / total)) }
}
struct LiveChrono: Equatable { var run: Bool; var start: Date; var acc: Double
    func elapsed(_ now: Date) -> Double { acc + (run ? now.timeIntervalSince(start) : 0) }
}
struct LiveMusic: Equatable { var key: String; var title: String; var artist: String; var app: String; var color: Color; var playing: Bool; var dur: Double; var pos: Double; var posAt: Date
    func position(_ now: Date) -> Double { let p = playing ? pos + now.timeIntervalSince(posAt) : pos; return dur > 0 ? min(dur, max(0, p)) : max(0, p) }
}

enum Sec: String, CaseIterable { case late = "En retard", today = "Aujourd’hui", tomorrow = "Demain", later = "Plus tard", none = "Sans date", done = "Terminées" }

func dayKey(_ d: Date = Date()) -> String { let f = DateFormatter(); f.dateFormat = "yyyy-MM-dd"; f.locale = Locale(identifier: "en_US_POSIX"); return f.string(from: d) }
func plusDays(_ n: Int) -> String { dayKey(Calendar.current.date(byAdding: .day, value: n, to: Date())!) }
let FR = Locale(identifier: "fr_FR")
func cap1(_ s: String) -> String { s.prefix(1).uppercased() + s.dropFirst() }
func newId() -> String { String(UUID().uuidString.replacingOccurrences(of: "-", with: "").lowercased().prefix(12)) }
func fmtClock(_ secs: Double) -> String {
    let s = Int(secs.rounded(.up)); let h = s / 3600, m = (s % 3600) / 60, x = s % 60
    return h > 0 ? String(format: "%d:%02d:%02d", h, m, x) : String(format: "%d:%02d", m, x)
}
func fmtChrono(_ secs: Double) -> String {
    let s = Int(secs); let h = s / 3600, m = (s % 3600) / 60, x = s % 60
    return h > 0 ? String(format: "%d:%02d:%02d", h, m, x) : String(format: "%d:%02d", m, x)
}

extension TaskItem {
    var sec: Sec {
        if d { return .done }
        if due.isEmpty { return .none }
        let k = dayKey()
        if due < k { return .late }; if due == k { return .today }; if due == plusDays(1) { return .tomorrow }
        return .later
    }
    var whenLabel: String {
        var parts: [String] = []
        switch sec {
        case .late: parts.append("En retard")
        case .tomorrow: parts.append("Demain")
        case .later:
            let f = DateFormatter(); f.dateFormat = "yyyy-MM-dd"
            if let dd = f.date(from: due) { let o = DateFormatter(); o.locale = FR; o.dateFormat = "EEE d MMM"; parts.append(o.string(from: dd)) }
        default: break
        }
        if !time.isEmpty { parts.append(time) }
        return parts.joined(separator: " · ")
    }
}

/// Saisie naturelle, comme sur le téléphone : « exo 18 demain 17h ! #maths »
struct Parsed { var t: String; var due: String?; var time: String?; var p: Int?; var f: String?; var hits: [String] }

func parseTask(_ raw: String, folders: [Folder]) -> Parsed {
    var s = " \(raw) "
    var due: String? = nil, time: String? = nil, p: Int? = nil, f: String? = nil
    var hits: [String] = []
    func take(_ pat: String) -> [String]? {
        guard let re = try? NSRegularExpression(pattern: pat, options: [.caseInsensitive]),
              let m = re.firstMatch(in: s, range: NSRange(s.startIndex..., in: s)), let r = Range(m.range, in: s) else { return nil }
        var g: [String] = []
        for i in 0..<m.numberOfRanges { if let rr = Range(m.range(at: i), in: s) { g.append(String(s[rr])) } else { g.append("") } }
        s.replaceSubrange(r, with: " ")
        return g
    }
    if take("\\s(apr[eè]s[- ]demain)\\s") != nil { due = plusDays(2); hits.append("Après-demain") }
    else if take("\\s(demain)\\s") != nil { due = plusDays(1); hits.append("Demain") }
    else if take("\\s(aujourd['’]hui|auj|ce soir)\\s") != nil { due = dayKey(); hits.append("Aujourd’hui") }
    else {
        let wd = ["lundi", "mardi", "mercredi", "jeudi", "vendredi", "samedi", "dimanche"]
        for (i, w) in wd.enumerated() where take("\\s(\(w))\\s") != nil {
            let cur = (Calendar.current.component(.weekday, from: Date()) + 5) % 7 // lundi = 0
            let k = (i - cur + 7) % 7
            due = plusDays(k); hits.append(cap1(w)); break
        }
    }
    if let m = take("\\s(?:à\\s)?(\\d{1,2})\\s?[h:]\\s?(\\d{2})?\\s"), let h = Int(m[1]), h < 24 {
        time = String(format: "%02d:%@", h, m[2].isEmpty ? "00" : m[2]); hits.append(time!); if due == nil { due = dayKey() }
    }
    if take("\\s!+\\s?") != nil { p = 3; hits.append("Important") }
    if let re = try? NSRegularExpression(pattern: "\\s#([^\\s#]+)"), let m = re.firstMatch(in: s, range: NSRange(s.startIndex..., in: s)),
       let r = Range(m.range, in: s), let wr = Range(m.range(at: 1), in: s) {
        let w = String(s[wr]).folding(options: [.diacriticInsensitive, .caseInsensitive], locale: FR)
        if let fo = folders.first(where: { $0.n.folding(options: [.diacriticInsensitive, .caseInsensitive], locale: FR).hasPrefix(w) }) {
            f = fo.n; s.replaceSubrange(r, with: " "); hits.append(fo.n)
        }
    }
    let title = cap1(s.replacingOccurrences(of: "\\s+", with: " ", options: .regularExpression).trimmingCharacters(in: .whitespaces))
    return Parsed(t: title, due: due, time: time, p: p, f: f, hits: hits)
}

/// Tout ce que le Mac sait : données du téléphone (dernière copie gardée sur le disque), ce qui tourne en direct, et les modifs à renvoyer.
final class Store: ObservableObject {
    static let shared = Store()

    @Published var folders: [Folder] = []
    @Published var tasks: [TaskItem] = []
    @Published var notes: [NoteItem] = []
    @Published var events: [Ev] = []
    @Published var timer: LiveTimer? = nil
    @Published var chrono: LiveChrono? = nil
    @Published var music: LiveMusic? = nil
    @Published var art: NSImage? = nil
    @Published var device: String = ""
    @Published var lastSeen: Date = .distantPast
    @Published var hasData = false

    private var artKey = ""
    private var pending: [[String: Any]] = []
    private var inflight: [(Date, [String: Any])] = []
    private var needFull = true

    let code: String = {
        if let c = UserDefaults.standard.string(forKey: "pairCode"), c.count == 6 { return c }
        let c = String(format: "%06d", Int.random(in: 0...999_999)); UserDefaults.standard.set(c, forKey: "pairCode"); return c
    }()

    var connected: Bool { Date().timeIntervalSince(lastSeen) < 8 }

    private var file: URL {
        let d = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask)[0].appendingPathComponent("Carnet", isDirectory: true)
        try? FileManager.default.createDirectory(at: d, withIntermediateDirectories: true)
        return d.appendingPathComponent("carnet.json")
    }

    init() {
        if let data = try? Data(contentsOf: file), let o = try? JSONSerialization.jsonObject(with: data) as? [String: Any] { load(o); hasData = true }
    }

    // ---------- lecture ----------
    private func load(_ o: [String: Any]) {
        func str(_ d: [String: Any], _ k: String) -> String { (d[k] as? String) ?? (d[k].map { "\($0)" } ?? "") }
        func bool(_ d: [String: Any], _ k: String) -> Bool { if let b = d[k] as? Bool { return b }; if let n = d[k] as? NSNumber { return n.intValue != 0 }; return (d[k] as? String) == "1" }
        func int(_ d: [String: Any], _ k: String) -> Int64 { (d[k] as? NSNumber)?.int64Value ?? Int64(str(d, k)) ?? 0 }
        folders = (o["folders"] as? [[String: Any]] ?? []).map { Folder(n: str($0, "n"), c: (($0["c"] as? String) ?? "#9ca3af")) }
        tasks = (o["tasks"] as? [[String: Any]] ?? []).map {
            TaskItem(id: str($0, "id"), t: str($0, "t"), f: str($0, "f"), due: str($0, "due"), time: str($0, "time"), p: Int(int($0, "p") == 0 ? 2 : int($0, "p")), d: bool($0, "d"), doneAt: int($0, "doneAt"))
        }
        notes = (o["notes"] as? [[String: Any]] ?? []).map {
            NoteItem(id: str($0, "id"), t: str($0, "t"), f: str($0, "f"), u: int($0, "u"), pin: bool($0, "pin"), tags: ($0["tags"] as? [String]) ?? [], x: str($0, "x"))
        }
    }

    private func save() {
        let o: [String: Any] = ["v": 1, "folders": folders.map { ["n": $0.n, "c": $0.c] }, "tasks": tasks.map { $0.json }, "notes": notes.map { $0.json }]
        if let d = try? JSONSerialization.data(withJSONObject: o) { try? d.write(to: file, options: .atomic) }
    }

    func folderColor(_ n: String) -> Color { Color.folder(folders.first { $0.n == n }?.c ?? "#9ca3af") }

    // ---------- échange avec le téléphone (appelé par le serveur) ----------
    func handle(_ body: [String: Any]) -> [String: Any] {
        let now = Date()
        let phoneNow = (body["now"] as? NSNumber)?.doubleValue ?? now.timeIntervalSince1970 * 1000
        let skew = now.timeIntervalSince1970 - phoneNow / 1000 // à ajouter aux heures du téléphone
        func at(_ ms: Double) -> Date { Date(timeIntervalSince1970: ms / 1000 + skew) }
        lastSeen = now
        device = (body["device"] as? String) ?? device
        if let st = body["state"] as? [String: Any] {
            load(st); hasData = true; needFull = false
            // les modifs du Mac pas encore revenues du téléphone restent visibles
            inflight = inflight.filter { now.timeIntervalSince($0.0) < 8 }
            for (_, op) in inflight { applyLocal(op) }
            save()
        }
        if let ev = body["events"] as? [[String: Any]] {
            events = ev.compactMap { e in
                guard let s = (e["s"] as? NSNumber)?.doubleValue, let en = (e["e"] as? NSNumber)?.doubleValue else { return nil }
                return Ev(t: (e["t"] as? String) ?? "", s: Date(timeIntervalSince1970: s / 1000), e: Date(timeIntervalSince1970: en / 1000), ad: (e["ad"] as? Bool) ?? false)
            }
        }
        let live = body["live"] as? [String: Any] ?? [:]
        if let t = live["timer"] as? [String: Any] {
            let v = LiveTimer(total: ((t["total"] as? NSNumber)?.doubleValue ?? 0) / 1000, endAt: at((t["endAt"] as? NSNumber)?.doubleValue ?? 0),
                              left: ((t["left"] as? NSNumber)?.doubleValue ?? 0) / 1000, run: (t["run"] as? Bool) ?? false, done: (t["done"] as? Bool) ?? false)
            if timer != v { timer = v }
        } else if timer != nil { timer = nil }
        if let c = live["chrono"] as? [String: Any] {
            let v = LiveChrono(run: (c["run"] as? Bool) ?? false, start: at((c["start"] as? NSNumber)?.doubleValue ?? 0), acc: ((c["acc"] as? NSNumber)?.doubleValue ?? 0) / 1000)
            if chrono != v { chrono = v }
        } else if chrono != nil { chrono = nil }
        var needArt = false
        if let m = live["music"] as? [String: Any] {
            let key = (m["key"] as? String) ?? ""
            if let b64 = m["art"] as? String, let d = Data(base64Encoded: b64), let img = NSImage(data: d) { art = img; artKey = key }
            else if key != artKey { needArt = true }
            var col = K.gold
            if let h = m["color"] as? String { col = Color.folder(h) }
            let v = LiveMusic(key: key, title: (m["title"] as? String) ?? "", artist: (m["artist"] as? String) ?? "", app: (m["app"] as? String) ?? "", color: col,
                              playing: (m["playing"] as? Bool) ?? false, dur: ((m["dur"] as? NSNumber)?.doubleValue ?? 0) / 1000,
                              pos: ((m["pos"] as? NSNumber)?.doubleValue ?? 0) / 1000, posAt: at((m["posAt"] as? NSNumber)?.doubleValue ?? 0))
            if music?.key != v.key || music?.playing != v.playing || abs((music?.position(now) ?? 0) - v.position(now)) > 2 { music = v }
        } else if music != nil { music = nil }

        let ops = pending; pending = []
        for op in ops { inflight.append((now, op)) }
        return ["ok": true, "need": needFull, "ops": ops, "artKey": artKey, "needArt": needArt, "name": Host.current().localizedName ?? "Mac"]
    }

    // ---------- modifs faites sur le Mac ----------
    private func send(_ op: [String: Any]) { applyLocal(op); pending.append(op); save() }

    private func applyLocal(_ op: [String: Any]) {
        switch op["op"] as? String {
        case "toggle":
            if let id = op["id"] as? String, let i = tasks.firstIndex(where: { $0.id == id }) {
                tasks[i].d.toggle(); tasks[i].doneAt = tasks[i].d ? Int64(Date().timeIntervalSince1970 * 1000) : 0
            }
        case "task":
            if let j = op["task"] as? [String: Any], let id = j["id"] as? String {
                let t = TaskItem(id: id, t: j["t"] as? String ?? "", f: j["f"] as? String ?? "", due: j["due"] as? String ?? "", time: j["time"] as? String ?? "",
                                 p: j["p"] as? Int ?? 2, d: (j["d"] as? Int ?? 0) != 0, doneAt: (j["doneAt"] as? Int64) ?? 0)
                if let i = tasks.firstIndex(where: { $0.id == id }) { tasks[i] = t } else { tasks.append(t) }
            }
        case "deltask": if let id = op["id"] as? String { tasks.removeAll { $0.id == id } }
        case "note":
            if let j = op["note"] as? [String: Any], let id = j["id"] as? String {
                let n = NoteItem(id: id, t: j["t"] as? String ?? "", f: j["f"] as? String ?? "", u: (j["u"] as? Int64) ?? 0, pin: (j["pin"] as? Int ?? 0) != 0, tags: j["tags"] as? [String] ?? [], x: j["x"] as? String ?? "")
                if let i = notes.firstIndex(where: { $0.id == id }) { notes[i] = n } else { notes.insert(n, at: 0) }
            }
        case "delnote": if let id = op["id"] as? String { notes.removeAll { $0.id == id } }
        default: break
        }
    }

    func toggle(_ t: TaskItem) { send(["op": "toggle", "id": t.id]) }
    func upsert(_ t: TaskItem) { send(["op": "task", "task": t.json]) }
    func delete(_ t: TaskItem) { send(["op": "deltask", "id": t.id]) }
    func upsert(_ n: NoteItem) { var n = n; n.u = Int64(Date().timeIntervalSince1970 * 1000); send(["op": "note", "note": n.json]) }
    func delete(_ n: NoteItem) { send(["op": "delnote", "id": n.id]) }
    func addTask(_ raw: String) {
        let p = parseTask(raw, folders: folders); guard !p.t.isEmpty else { return }
        upsert(TaskItem(id: newId(), t: p.t, f: p.f ?? folders.first?.n ?? "Perso", due: p.due ?? dayKey(), time: p.time ?? "", p: p.p ?? 2, d: false, doneAt: 0))
    }
    func remote(_ op: String, _ a: String, ms: Double = 0) { var o: [String: Any] = ["op": op, "a": a]; if ms > 0 { o["ms"] = Int64(ms) }; pending.append(o) }

    // ---------- vues ----------
    var order: (TaskItem, TaskItem) -> Bool { { a, b in
        let ka = (a.due.isEmpty ? "9999" : a.due, a.time.isEmpty ? "99" : a.time, -a.p), kb = (b.due.isEmpty ? "9999" : b.due, b.time.isEmpty ? "99" : b.time, -b.p)
        return ka < kb
    } }
    var todayList: [TaskItem] { let k = dayKey(); return tasks.filter { $0.due == k || (!$0.due.isEmpty && $0.due < k && !$0.d) }.sorted(by: order) }
    func section(_ s: Sec) -> [TaskItem] {
        let l = tasks.filter { $0.sec == s }
        return s == .done ? l.sorted { $0.doneAt > $1.doneAt } : l.sorted(by: order)
    }
    var sortedNotes: [NoteItem] { notes.sorted { ($0.pin ? 1 : 0, $0.u) > ($1.pin ? 1 : 0, $1.u) } }
}
