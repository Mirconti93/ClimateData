import SwiftUI

@main
@MainActor
struct ClimateDataApp: App {
    @StateObject private var model: HomeModel

    init() {
        let container = AppContainer()
        _model = StateObject(wrappedValue: HomeModel(getAppInfo: container.getAppInfo))
    }

    var body: some Scene {
        WindowGroup {
            VStack(alignment: .leading, spacing: 16) {
                Text(model.title).font(.largeTitle).accessibilityAddTraits(.isHeader)
                Text(model.summary)
                Spacer()
            }
            .padding()
        }
    }
}
