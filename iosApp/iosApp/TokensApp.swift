import SwiftUI
import TokensShared

@main
struct TokensApp: App {
    var body: some Scene {
        WindowGroup {
            TokensView()
                .ignoresSafeArea()
        }
    }
}

private struct TokensView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        MainViewControllerKt.mainViewController()
    }

    func updateUIViewController(_ controller: UIViewController, context: Context) {}
}
