import SwiftUI
import TokensShared

@main
struct TokensApp: App {
    @Environment(\.scenePhase) private var scenePhase

    var body: some Scene {
        WindowGroup {
            TokensView()
                .ignoresSafeArea()
                .onAppear { MainViewControllerKt.iosAppOnStart() }
                .onDisappear { MainViewControllerKt.iosAppOnStop() }
                .onChange(of: scenePhase) { phase in
                    if phase == .active {
                        MainViewControllerKt.iosAppOnStart()
                    } else {
                        MainViewControllerKt.iosAppOnStop()
                    }
                }
        }
    }
}

private struct TokensView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        MainViewControllerKt.mainViewController()
    }

    func updateUIViewController(_ controller: UIViewController, context: Context) {}
}
