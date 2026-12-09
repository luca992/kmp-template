import SwiftUI

/// The colours the Compose and HTML frontends name `positive` and `warning`, legible as text in light and dark mode.
extension Color {
    static let positive = Color(
        light: UIColor(red: 0.18, green: 0.49, blue: 0.20, alpha: 1),
        dark: UIColor(red: 0.49, green: 0.78, blue: 0.52, alpha: 1)
    )
    static let warning = Color(
        light: UIColor(red: 0.70, green: 0.37, blue: 0, alpha: 1),
        dark: UIColor(red: 0.94, green: 0.63, blue: 0.29, alpha: 1)
    )

    private init(light: UIColor, dark: UIColor) {
        self.init(uiColor: UIColor { traits in traits.userInterfaceStyle == .dark ? dark : light })
    }
}
