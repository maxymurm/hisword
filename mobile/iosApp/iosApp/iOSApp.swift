import BackgroundTasks
import SwiftUI
import WidgetKit
import ComposeApp

@main
struct iOSApp: App {

    init() {
        // Hydrate Firebase project config from bundled GoogleService-Info.plist (gitignored)
        if let plistPath = Bundle.main.path(forResource: "GoogleService-Info", ofType: "plist"),
           let dict = NSDictionary(contentsOfFile: plistPath) {
            if let projectId = dict["PROJECT_ID"] as? String {
                ApiConfig.shared.FIREBASE_PROJECT_ID = projectId
            }
            if let apiKey = dict["API_KEY"] as? String {
                ApiConfig.shared.FIREBASE_API_KEY = apiKey
            }
        }

        StoreKit2BridgeHolder.shared.delegate = StoreKit2Bridge()
        VotdWidgetBridgeHolder.shared.onReloadTimelines = {
            WidgetCenter.shared.reloadAllTimelines()
        }
        KoinHelperKt.doInitKoinIos()

        BGTaskScheduler.shared.register(
            forTaskWithIdentifier: "com.adventdigital.hisword.sync.refresh",
            using: nil
        ) { task in
            task.expirationHandler = {
                task.setTaskCompleted(success: false)
            }
            task.setTaskCompleted(success: true)
        }
    }

    var body: some Scene {
        WindowGroup {
            ContentView()
                .onOpenURL { url in
                    DeepLinkHandler.shared.emit(uri: url.absoluteString)
                }
        }
    }
}

struct ContentView: View {
    var body: some View {
        ComposeView()
            .ignoresSafeArea(.all)
    }
}

struct ComposeView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        MainViewControllerKt.MainViewController()
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}
