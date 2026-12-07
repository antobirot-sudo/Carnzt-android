import SwiftUI
import AppKit

/// L'appli ouverte : Aujourd'hui, Notes, Tâches — comme sur le téléphone, pensée pour la souris et le clavier.
struct PanelView: View {
    var close: () -> Void
    @EnvironmentObject var store: Store
    @EnvironmentObject var ui: UIState
    @Namespace private var tabNS
    private let tabs = ["Aujourd’hui", "Notes", "Tâches"]

    var body: some View {
        VStack(spacing: 0) {
            HStack(spacing: 14) {
                HStack(spacing: 2) {
                    ForEach(tabs.indices, id: \.self) { i in
                        Button { withAnimation(.spring(response: 0.35, dampingFraction: 0.8)) { ui.tab = i } } label: {
                            Text(tabs[i]).font(.sans(13, .semibold)).foregroundColor(ui.tab == i ? .black : .white.opacity(0.75))
                                .padding(.horizontal, 14).frame(height: 30)
                                .background { if ui.tab == i { Capsule().fill(K.cream).matchedGeometryEffect(id: "tab", in: tabNS) } }
                        }.buttonStyle(.plain)
                    }
                }
                .padding(3).background(Capsule().fill(Color.white.opacity(0.08)))
                Spacer()
                PhoneBadge()
                Button(action: close) {
                    Image(systemName: "xmark").font(.system(size: 11, weight: .bold)).foregroundColor(.white.opacity(0.8)).frame(width: 28, height: 28).background(Circle().fill(Color.white.opacity(0.1)))
                }.buttonStyle(Press()).keyboardShortcut(.cancelAction)
            }
            .padding(.horizontal, 20).padding(.top, 16).padding(.bottom, 12)
            Rectangle().fill(K.line).frame(height: 1)
            ZStack {
                switch ui.tab {
                case 0: TodayTab().transition(.opacity)
                case 1: NotesTab().transition(.opacity)
                default: TasksTab().transition(.opacity)
                }
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
        }
        .preferredColorScheme(.dark)
    }
}

/// Pastille d'état du lien avec le téléphone.
struct PhoneBadge: View {
    @EnvironmentObject var store: Store
    var body: some View {
        TimelineView(.periodic(from: .now, by: 2)) { _ in
            HStack(spacing: 6) {
                Circle().fill(store.connected ? K.green : K.muted).frame(width: 7, height: 7)
                Text(store.connected ? store.device : "Code \(store.code)").font(.sans(12, .medium)).foregroundColor(.white.opacity(0.7)).lineLimit(1)
            }
            .padding(.horizontal, 10).frame(height: 28).background(Capsule().fill(Color.white.opacity(0.06)))
            .help(store.connected ? "Le téléphone est relié" : "Dans Carnet sur le téléphone : Réglages › Mac, tape ce code (même Wi-Fi).")
        }
    }
}

// ——— Aujourd'hui ———

struct TodayTab: View {
    @EnvironmentObject var store: Store
    private var greet: String { let h = Calendar.current.component(.hour, from: Date()); return h < 5 ? "Bonne nuit" : h < 18 ? "Bonjour" : "Bonsoir" }
    private var date: String { let f = DateFormatter(); f.locale = FR; f.dateFormat = "EEEE d MMMM"; return cap1(f.string(from: Date())) }

    var body: some View {
        let list = store.todayList
        let done = list.filter { $0.d }.count
        HStack(alignment: .top, spacing: 18) {
            VStack(alignment: .leading, spacing: 14) {
                VStack(alignment: .leading, spacing: 2) {
                    Text(date.uppercased()).font(.sans(11, .bold)).tracking(0.9).foregroundColor(K.gold)
                    Text("\(greet), Anto").font(.serif(30, .medium)).foregroundColor(.white)
                }
                HStack(spacing: 14) {
                    Ring(p: list.isEmpty ? 0 : Double(done) / Double(list.count), color: K.green, width: 4).frame(width: 40, height: 40)
                        .overlay(Text("\(done)").font(.num(13, .bold)).foregroundColor(.white))
                    VStack(alignment: .leading, spacing: 1) {
                        Text(list.isEmpty ? "Rien de prévu aujourd’hui" : list.count == done ? "Tout est fait" : "\(list.count - done) à faire").font(.sans(15, .semibold)).foregroundColor(.white)
                        Text(list.isEmpty ? "Ajoute une tâche dans l’onglet Tâches" : "\(done) sur \(list.count) terminées").font(.sans(12)).foregroundColor(K.muted)
                    }
                    Spacer()
                }
                .padding(14).background(RoundedRectangle(cornerRadius: 18, style: .continuous).fill(K.card))
                AddTaskField()
                ScrollView {
                    LazyVStack(spacing: 2) { ForEach(list) { TaskRow(task: $0) } }
                }
            }
            .frame(maxWidth: .infinity)
            VStack(alignment: .leading, spacing: 12) {
                SideLive()
                Agenda()
                Spacer(minLength: 0)
            }
            .frame(width: 250)
        }
        .padding(20)
    }
}

/// Ce qui tourne sur le téléphone, avec les commandes.
struct SideLive: View {
    @EnvironmentObject var store: Store
    var body: some View {
        if store.connected && (store.timer != nil || store.chrono != nil || store.music != nil) {
            VStack(alignment: .leading, spacing: 8) {
                Text("EN COURS").font(.sans(10, .bold)).tracking(0.9).foregroundColor(K.muted)
                LiveDetail(timer: store.timer, chrono: store.chrono, music: store.music, width: 250)
                    .background(RoundedRectangle(cornerRadius: 18, style: .continuous).fill(K.card))
            }
        }
    }
}

struct Agenda: View {
    @EnvironmentObject var store: Store
    var body: some View {
        let evs = store.events.filter { $0.e > Date() }.prefix(6)
        VStack(alignment: .leading, spacing: 8) {
            Text("AGENDA").font(.sans(10, .bold)).tracking(0.9).foregroundColor(K.muted)
            if evs.isEmpty {
                Text(store.connected ? "Rien de prévu cette semaine." : "L’agenda arrive quand le téléphone est relié.").font(.sans(12)).foregroundColor(K.muted)
            }
            ForEach(Array(evs)) { e in
                HStack(alignment: .top, spacing: 10) {
                    Capsule().fill(K.gold).frame(width: 3, height: 30)
                    VStack(alignment: .leading, spacing: 1) {
                        Text(e.t).font(.sans(13, .semibold)).foregroundColor(.white).lineLimit(1)
                        Text(evLabel(e)).font(.sans(11)).foregroundColor(K.muted)
                    }
                }
            }
        }
        .padding(14).frame(maxWidth: .infinity, alignment: .leading)
        .background(RoundedRectangle(cornerRadius: 18, style: .continuous).fill(K.card))
    }
    private func evLabel(_ e: Ev) -> String {
        let cal = Calendar.current
        let day = cal.isDateInToday(e.s) ? "Aujourd’hui" : cal.isDateInTomorrow(e.s) ? "Demain" : { let f = DateFormatter(); f.locale = FR; f.dateFormat = "EEE d"; return cap1(f.string(from: e.s)) }()
        if e.ad { return day }
        let f = DateFormatter(); f.dateFormat = "HH:mm"
        return "\(day) · \(f.string(from: e.s))"
    }
}

// ——— Tâches ———

struct AddTaskField: View {
    @EnvironmentObject var store: Store
    @State private var text = ""
    @FocusState private var focus: Bool
    var body: some View {
        let p = parseTask(text, folders: store.folders)
        VStack(alignment: .leading, spacing: 6) {
            HStack(spacing: 10) {
                Image(systemName: "plus").font(.system(size: 13, weight: .bold)).foregroundColor(K.gold)
                TextField("Nouvelle tâche — ex : exo 18 demain 17h ! #maths", text: $text)
                    .textFieldStyle(.plain).font(.sans(14)).foregroundColor(.white).focused($focus)
                    .onSubmit { store.addTask(text); text = "" }
                if !p.t.isEmpty {
                    Button { store.addTask(text); text = "" } label: {
                        Image(systemName: "checkmark").font(.system(size: 12, weight: .bold)).foregroundColor(.black).frame(width: 26, height: 26).background(Circle().fill(K.green))
                    }.buttonStyle(Press()).transition(.scale.combined(with: .opacity))
                }
            }
            .padding(.horizontal, 14).frame(height: 44)
            .background(RoundedRectangle(cornerRadius: 14, style: .continuous).fill(Color.white.opacity(focus ? 0.1 : 0.07)))
            .animation(.spring(response: 0.3, dampingFraction: 0.7), value: p.t.isEmpty)
            if !p.hits.isEmpty {
                Text(p.hits.joined(separator: "  ·  ")).font(.sans(11, .bold)).foregroundColor(K.gold).padding(.leading, 4)
            }
        }
    }
}

struct TaskRow: View {
    var task: TaskItem
    @EnvironmentObject var store: Store
    @State private var hover = false
    var body: some View {
        let c = store.folderColor(task.f)
        HStack(spacing: 12) {
            Button { withAnimation(.spring(response: 0.35, dampingFraction: 0.6)) { store.toggle(task) } } label: {
                ZStack {
                    Circle().strokeBorder(task.d ? K.green : c, lineWidth: 2).background(Circle().fill(task.d ? K.green : .clear))
                    if task.d { Image(systemName: "checkmark").font(.system(size: 10, weight: .heavy)).foregroundColor(.black).transition(.scale) }
                }.frame(width: 22, height: 22)
            }.buttonStyle(Press())
            VStack(alignment: .leading, spacing: 2) {
                Text(task.t).font(.sans(14, .medium)).foregroundColor(task.d ? .white.opacity(0.4) : .white).strikethrough(task.d, color: .white.opacity(0.4)).lineLimit(2)
                HStack(spacing: 6) {
                    Circle().fill(c).frame(width: 6, height: 6)
                    Text(task.f).font(.sans(11)).foregroundColor(K.muted)
                    if task.p >= 3 { Text("Important").font(.sans(11, .semibold)).foregroundColor(K.acc) }
                }
            }
            Spacer()
            if !task.whenLabel.isEmpty {
                Text(task.whenLabel).font(.sans(12, .semibold)).foregroundColor(task.sec == .late ? K.red : .white.opacity(0.65))
            }
            if hover {
                Button { withAnimation { store.delete(task) } } label: {
                    Image(systemName: "trash").font(.system(size: 12)).foregroundColor(K.muted).frame(width: 26, height: 26)
                }.buttonStyle(Press()).help("Supprimer").transition(.opacity)
            }
        }
        .padding(.horizontal, 10).padding(.vertical, 8)
        .background(RoundedRectangle(cornerRadius: 12, style: .continuous).fill(Color.white.opacity(hover ? 0.05 : 0)))
        .onHover { h in withAnimation(.easeOut(duration: 0.15)) { hover = h } }
    }
}

struct TasksTab: View {
    @EnvironmentObject var store: Store
    @State private var showDone = false
    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            AddTaskField()
            ScrollView {
                LazyVStack(alignment: .leading, spacing: 2) {
                    ForEach(Sec.allCases, id: \.self) { s in
                        let l = store.section(s)
                        if !l.isEmpty && (s != .done || showDone) {
                            HStack {
                                Text(s.rawValue.uppercased()).font(.sans(11, .bold)).tracking(0.9).foregroundColor(s == .late ? K.red : K.muted)
                                Text("\(l.count)").font(.sans(11, .semibold)).foregroundColor(K.muted.opacity(0.7))
                            }.padding(.top, 14).padding(.leading, 10).padding(.bottom, 2)
                            ForEach(s == .done ? Array(l.prefix(30)) : l) { TaskRow(task: $0) }
                        }
                    }
                    let nd = store.section(.done).count
                    if nd > 0 {
                        Button { withAnimation { showDone.toggle() } } label: {
                            Text(showDone ? "Masquer les terminées" : "Voir les \(nd) terminées").font(.sans(12, .semibold)).foregroundColor(K.gold)
                        }.buttonStyle(.plain).padding(.top, 14).padding(.leading, 10)
                    }
                }.padding(.bottom, 16)
            }
        }
        .padding(20)
    }
}

// ——— Notes ———

struct NotesTab: View {
    @EnvironmentObject var store: Store
    @State private var sel: String? = nil
    @State private var q = ""
    var body: some View {
        let notes = store.sortedNotes.filter { q.isEmpty || ($0.t + " " + $0.x).localizedCaseInsensitiveContains(q) }
        HStack(spacing: 0) {
            VStack(spacing: 10) {
                HStack(spacing: 8) {
                    HStack(spacing: 6) {
                        Image(systemName: "magnifyingglass").font(.system(size: 11)).foregroundColor(K.muted)
                        TextField("Rechercher", text: $q).textFieldStyle(.plain).font(.sans(13)).foregroundColor(.white)
                    }.padding(.horizontal, 10).frame(height: 32).background(RoundedRectangle(cornerRadius: 10, style: .continuous).fill(Color.white.opacity(0.07)))
                    Button {
                        let n = NoteItem(id: newId(), t: "", f: store.folders.first?.n ?? "Perso", u: Int64(Date().timeIntervalSince1970 * 1000), pin: false, tags: [], x: "")
                        store.upsert(n); sel = n.id
                    } label: {
                        Image(systemName: "square.and.pencil").font(.system(size: 13, weight: .semibold)).foregroundColor(.black).frame(width: 32, height: 32).background(RoundedRectangle(cornerRadius: 10, style: .continuous).fill(K.gold))
                    }.buttonStyle(Press()).help("Nouvelle note")
                }
                ScrollView {
                    LazyVStack(spacing: 4) {
                        ForEach(notes) { n in
                            Button { sel = n.id } label: { NoteCell(note: n, on: sel == n.id) }.buttonStyle(.plain)
                        }
                    }
                }
            }
            .padding(14).frame(width: 250)
            Rectangle().fill(K.line).frame(width: 1)
            if let id = sel ?? notes.first?.id, let n = store.notes.first(where: { $0.id == id }) {
                NoteEditor(note: n).id(n.id)
            } else {
                VStack(spacing: 8) {
                    Image(systemName: "note.text").font(.system(size: 28)).foregroundColor(K.muted)
                    Text("Aucune note").font(.sans(14)).foregroundColor(K.muted)
                }.frame(maxWidth: .infinity, maxHeight: .infinity)
            }
        }
    }
}

struct NoteCell: View {
    var note: NoteItem; var on: Bool
    @EnvironmentObject var store: Store
    var body: some View {
        VStack(alignment: .leading, spacing: 3) {
            HStack(spacing: 6) {
                Circle().fill(store.folderColor(note.f)).frame(width: 6, height: 6)
                Text(note.f).font(.sans(10, .semibold)).foregroundColor(K.muted)
                Spacer()
                if note.pin { Image(systemName: "pin.fill").font(.system(size: 9)).foregroundColor(K.gold) }
            }
            Text(note.t.isEmpty ? "Sans titre" : note.t).font(.serif(14, .medium)).foregroundColor(.white).lineLimit(1)
            Text(note.excerpt).font(.sans(11)).foregroundColor(.white.opacity(0.5)).lineLimit(2)
        }
        .padding(10).frame(maxWidth: .infinity, alignment: .leading)
        .background(RoundedRectangle(cornerRadius: 12, style: .continuous).fill(on ? Color.white.opacity(0.12) : Color.clear))
        .contentShape(Rectangle())
    }
}

struct NoteEditor: View {
    let note: NoteItem
    @EnvironmentObject var store: Store
    @State private var title = ""
    @State private var body_ = ""
    @State private var saveWork: DispatchWorkItem?
    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack(spacing: 8) {
                Circle().fill(store.folderColor(note.f)).frame(width: 8, height: 8)
                Menu(note.f) {
                    ForEach(store.folders, id: \.n) { f in Button(f.n) { var n = current(); n.f = f.n; store.upsert(n) } }
                }.menuStyle(.borderlessButton).fixedSize().font(.sans(12, .semibold))
                Spacer()
                Button { var n = current(); n.pin.toggle(); store.upsert(n) } label: {
                    Image(systemName: note.pin ? "pin.fill" : "pin").foregroundColor(note.pin ? K.gold : K.muted)
                }.buttonStyle(Press()).help(note.pin ? "Désépingler" : "Épingler")
                Button { store.delete(note) } label: { Image(systemName: "trash").foregroundColor(K.muted) }.buttonStyle(Press()).help("Supprimer la note")
            }
            TextField("Titre", text: $title).textFieldStyle(.plain).font(.serif(26, .medium)).foregroundColor(.white)
                .onChange(of: title) { _ in later() }
            TextEditor(text: $body_).font(.sans(14)).foregroundColor(.white.opacity(0.9)).scrollContentBackground(.hidden).lineSpacing(4)
                .onChange(of: body_) { _ in later() }
        }
        .padding(.horizontal, 22).padding(.vertical, 16)
        .onAppear { title = note.t; body_ = note.x }
        .onDisappear { flush() }
    }
    private func current() -> NoteItem { var n = store.notes.first(where: { $0.id == note.id }) ?? note; n.t = title; n.x = body_; return n }
    private func later() {
        saveWork?.cancel()
        let w = DispatchWorkItem { flush() }
        saveWork = w
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.8, execute: w)
    }
    private func flush() {
        let n = current()
        if n.t != note.t || n.x != note.x { store.upsert(n) }
    }
}
