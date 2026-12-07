import SwiftUI
import AppKit
import CoreText

// Même palette que Carnet sur le téléphone (mode veille sombre).
enum K {
    static let night = Color(hex: 0x15120E)
    static let ink = Color(hex: 0x1C1A17)
    static let cream = Color(hex: 0xF4EFE7)
    static let gold = Color(hex: 0xE9B872)
    static let acc = Color(hex: 0xC8502C)
    static let muted = Color(hex: 0x8E8E93)
    static let green = Color(hex: 0x30D158)
    static let red = Color(hex: 0xFF6B5E)
    static let orange = Color(hex: 0xFF9F0A)
    static let chrono = Color(hex: 0xEDE7DC)
    static let line = Color.white.opacity(0.08)
    static let card = Color.white.opacity(0.06)
}

extension Color {
    init(hex: UInt32, alpha: Double = 1) {
        self.init(.sRGB, red: Double((hex >> 16) & 0xFF) / 255, green: Double((hex >> 8) & 0xFF) / 255, blue: Double(hex & 0xFF) / 255, opacity: alpha)
    }
    /// « #7c5cff » → couleur, adoucie comme sur le téléphone
    static func folder(_ s: String) -> Color {
        var h = s.trimmingCharacters(in: .whitespaces); if h.hasPrefix("#") { h.removeFirst() }
        guard h.count == 6, let v = UInt32(h, radix: 16) else { return K.muted }
        let r = Double((v >> 16) & 0xFF) / 255, g = Double((v >> 8) & 0xFF) / 255, b = Double(v & 0xFF) / 255
        let m = (0.54, 0.51, 0.47)
        return Color(.sRGB, red: r * 0.8 + m.0 * 0.2, green: g * 0.8 + m.1 * 0.2, blue: b * 0.8 + m.2 * 0.2, opacity: 1)
    }
}

enum Fonts {
    static func register() {
        for name in ["Fraunces", "DMSans"] {
            if let url = Bundle.main.url(forResource: name, withExtension: "ttf") {
                CTFontManagerRegisterFontsForURL(url as CFURL, .process, nil)
            }
        }
    }
}

extension Font {
    static func sans(_ s: CGFloat, _ w: Font.Weight = .regular) -> Font { .custom("DM Sans", size: s).weight(w) }
    static func serif(_ s: CGFloat, _ w: Font.Weight = .regular) -> Font { .custom("Fraunces", size: s).weight(w) }
    static func num(_ s: CGFloat, _ w: Font.Weight = .medium) -> Font { .system(size: s, weight: w, design: .rounded).monospacedDigit() }
}

/// Verre de macOS (flou de ce qu'il y a derrière la fenêtre).
struct Glass: NSViewRepresentable {
    var material: NSVisualEffectView.Material = .hudWindow
    func makeNSView(context: Context) -> NSVisualEffectView {
        let v = NSVisualEffectView()
        v.material = material; v.blendingMode = .behindWindow; v.state = .active
        v.appearance = NSAppearance(named: .darkAqua)
        return v
    }
    func updateNSView(_ v: NSVisualEffectView, context: Context) { v.material = material }
}

/// Anneau de progression.
struct Ring: View {
    var p: Double; var color: Color; var width: CGFloat = 3
    var body: some View {
        ZStack {
            Circle().stroke(color.opacity(0.2), lineWidth: width)
            Circle().trim(from: 0, to: max(0.001, min(1, p))).stroke(color, style: StrokeStyle(lineWidth: width, lineCap: .round)).rotationEffect(.degrees(-90))
        }
    }
}

/// Bouton discret qui s'enfonce au clic.
struct Press: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label.scaleEffect(configuration.isPressed ? 0.95 : 1).animation(.spring(response: 0.25, dampingFraction: 0.6), value: configuration.isPressed)
    }
}

/// Trois barres qui dansent (musique).
struct Bars: View {
    var color: Color; var playing: Bool
    @State private var t = false
    var body: some View {
        HStack(spacing: 2) {
            ForEach(0..<3) { i in
                Capsule().fill(color).frame(width: 3, height: playing ? (t ? [12, 6, 10][i] : [5, 12, 7][i]) : 4)
                    .animation(playing ? .easeInOut(duration: [0.42, 0.55, 0.36][i]).repeatForever(autoreverses: true) : .default, value: t)
            }
        }.frame(height: 14).onAppear { t.toggle() }
    }
}
