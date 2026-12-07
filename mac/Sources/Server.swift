import Foundation
import Network

/// Petit serveur HTTP local : le téléphone le trouve par Bonjour (« _carnet._tcp ») et lui parle toutes les 2 s.
final class LinkServer {
    private var listener: NWListener?
    private let store: Store

    init(store: Store) { self.store = store }

    func start() {
        let params = NWParameters.tcp
        params.allowLocalEndpointReuse = true
        let l = (try? NWListener(using: params, on: 47800)) ?? (try? NWListener(using: params))
        guard let l else { return }
        l.service = NWListener.Service(name: "Carnet · " + (Host.current().localizedName ?? "Mac"), type: "_carnet._tcp")
        l.newConnectionHandler = { [weak self] c in self?.serve(c) }
        l.stateUpdateHandler = { [weak self] st in
            if case .failed = st { self?.listener?.cancel(); DispatchQueue.main.asyncAfter(deadline: .now() + 3) { self?.start() } }
        }
        l.start(queue: .main)
        listener = l
    }

    private func serve(_ c: NWConnection) {
        c.start(queue: .main)
        read(c, Data())
    }

    private func read(_ c: NWConnection, _ buf: Data) {
        c.receive(minimumIncompleteLength: 1, maximumLength: 1 << 20) { [weak self] data, _, done, err in
            guard let self else { return }
            var b = buf
            if let data { b.append(data) }
            if let (head, body) = Self.split(b) {
                self.answer(c, head, body)
            } else if done || err != nil || b.count > 8 << 20 {
                c.cancel()
            } else {
                self.read(c, b)
            }
        }
    }

    /// Renvoie (en-têtes, corps) quand la requête est complète.
    private static func split(_ b: Data) -> (String, Data)? {
        guard let r = b.range(of: Data("\r\n\r\n".utf8)) else { return nil }
        let head = String(decoding: b[..<r.lowerBound], as: UTF8.self)
        var len = 0
        for line in head.split(separator: "\r\n") where line.lowercased().hasPrefix("content-length:") {
            len = Int(line.split(separator: ":")[1].trimmingCharacters(in: .whitespaces)) ?? 0
        }
        let body = b[r.upperBound...]
        return body.count >= len ? (head, Data(body.prefix(len))) : nil
    }

    private func answer(_ c: NWConnection, _ head: String, _ body: Data) {
        var key = ""
        for line in head.split(separator: "\r\n") where line.lowercased().hasPrefix("x-key:") {
            key = line.split(separator: ":", maxSplits: 1)[1].trimmingCharacters(in: .whitespaces)
        }
        let path = head.split(separator: " ").dropFirst().first.map(String.init) ?? "/"
        var status = "200 OK"
        var out: [String: Any] = ["ok": true]
        if path.hasPrefix("/sync") {
            if key != store.code { status = "401 Unauthorized"; out = ["error": "code"] }
            else if let o = try? JSONSerialization.jsonObject(with: body) as? [String: Any] { out = store.handle(o) }
            else { status = "400 Bad Request"; out = ["error": "json"] }
        }
        let data = (try? JSONSerialization.data(withJSONObject: out)) ?? Data("{}".utf8)
        var resp = Data("HTTP/1.1 \(status)\r\nContent-Type: application/json\r\nContent-Length: \(data.count)\r\nConnection: close\r\n\r\n".utf8)
        resp.append(data)
        c.send(content: resp, completion: .contentProcessed { _ in c.cancel() })
    }
}
