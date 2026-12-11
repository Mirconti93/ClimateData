import ClimateShared

@MainActor
final class AppContainer {
    private let graph = AppGraph()
    var getAppInfo: GetAppInfo { graph.getAppInfo }
}
