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

// MARK: - iPhone Duo & iPad Adaptive Window Host (Size Classes + Window Only)

struct ContentView: View {
    @Environment(\.horizontalSizeClass) private var horizontalSizeClass
    @Environment(\.verticalSizeClass) private var verticalSizeClass

    @State private var systemBarEdge: HorizontalEdge?
    @AppStorage("tabs.systemBarEdge") private var lastSystemBarEdge = ""
    @State private var windowSize: CGSize = .zero
    @State private var windowInsets = EdgeInsets()

    /// Debug stand-in for testing iPhone Duo vertical side tabs on any simulator without Duo hardware:
    /// launch with `-HisWordDebugVerticalBarEdge trailing` or `-HisWordDebugVerticalBarEdge leading`.
    private static let debugSystemBarEdge: HorizontalEdge? = {
        #if DEBUG
        switch UserDefaults.standard.string(forKey: "HisWordDebugVerticalBarEdge") {
        case "leading": return .leading
        case "trailing": return .trailing
        default: return nil
        }
        #else
        return nil
        #endif
    }()

    private var effectiveSystemBarEdge: HorizontalEdge? {
        Self.debugSystemBarEdge ?? systemBarEdge
    }

    private var isWideLayout: Bool {
        horizontalSizeClass == .regular && verticalSizeClass == .regular
    }

    private var sideTabEdge: HorizontalEdge? {
        if let edge = effectiveSystemBarEdge { return edge }
        guard isWideLayout else { return nil }
        return lastSystemBarEdge == "trailing" ? .trailing : .leading
    }

    private var tabsSitLow: Bool {
        effectiveSystemBarEdge != nil
    }

    private var tabEdgeInset: CGFloat {
        guard tabsSitLow, let edge = sideTabEdge else { return 0 }
        return edge == .leading ? windowInsets.leading : windowInsets.trailing
    }

    private var tabsShareSystemColumn: Bool {
        tabEdgeInset >= 44
    }

    var body: some View {
        // Measure window size and safeAreaInsets OUTSIDE any `.ignoresSafeArea` container (§5)
        // so the system column inset never zeroes out when shared-column mode activates.
        GeometryReader { geo in
            windowContent(geo: geo)
        }
        .readingSystemBarEdge($systemBarEdge)
    }

    @ViewBuilder
    private func windowContent(geo: GeometryProxy) -> some View {
        ComposeView()
            .ignoresSafeArea(.all)
            .onAppear {
                windowSize = geo.size
                windowInsets = geo.safeAreaInsets
                pushLayoutMetrics(size: geo.size, insets: geo.safeAreaInsets)
            }
            .onChange(of: geo.size) { _, newSize in
                windowSize = newSize
                pushLayoutMetrics(size: newSize, insets: windowInsets)
            }
            .onChange(of: geo.safeAreaInsets) { _, newInsets in
                windowInsets = newInsets
                pushLayoutMetrics(size: windowSize, insets: newInsets)
            }
            .onChange(of: horizontalSizeClass) { _, _ in
                pushLayoutMetrics(size: windowSize, insets: windowInsets)
            }
            .onChange(of: verticalSizeClass) { _, _ in
                pushLayoutMetrics(size: windowSize, insets: windowInsets)
            }
            .onChange(of: systemBarEdge) { _, newEdge in
                if let newEdge {
                    lastSystemBarEdge = newEdge == .trailing ? "trailing" : "leading"
                }
                pushLayoutMetrics(size: windowSize, insets: windowInsets)
            }
    }

    private func pushLayoutMetrics(size: CGSize, insets: EdgeInsets) {
        guard size.width > 0, size.height > 0 else { return }
        let edgeName: String? = switch effectiveSystemBarEdge {
        case .leading: "leading"
        case .trailing: "trailing"
        case nil: nil
        }
        AdaptiveLayoutBridge.shared.updateFromIos(
            widthDp: Double(size.width),
            heightDp: Double(size.height),
            horizontalRegular: horizontalSizeClass == .regular,
            verticalRegular: verticalSizeClass == .regular,
            systemBarEdgeName: edgeName,
            safeTopDp: Double(insets.top),
            safeBottomDp: Double(insets.bottom),
            safeLeadingDp: Double(insets.leading),
            safeTrailingDp: Double(insets.trailing)
        )
    }
}

// MARK: - iOS 27.1+ System Vertical Bar Edge Reader (iPhone Duo)

private extension View {
    @ViewBuilder
    func readingSystemBarEdge(_ edge: Binding<HorizontalEdge?>) -> some View {
        #if compiler(>=6.4) // Xcode 27+ = Swift 6.4; Xcode 26.x <= 6.3
        if #available(iOS 27.1, *) {
            modifier(SystemBarEdgeReader(edge: edge))
        } else {
            self
        }
        #else
        self
        #endif
    }
}

#if compiler(>=6.4)
@available(iOS 27.1, *)
private struct SystemBarEdgeReader: ViewModifier {
    @Environment(\.toolbarVerticalEdge) private var systemEdge
    @Binding var edge: HorizontalEdge?

    func body(content: Content) -> some View {
        content
            .onAppear { edge = systemEdge }
            .onChange(of: systemEdge) { _, newValue in
                edge = newValue
            }
    }
}
#endif

struct ComposeView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        MainViewControllerKt.MainViewController()
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}
