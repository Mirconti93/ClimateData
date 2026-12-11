import ClimateShared
import SwiftUI

@MainActor
final class HomeModel: ObservableObject {
    let title: String
    let summary: String

    init(getAppInfo: GetAppInfo) {
        let info = getAppInfo.execute()
        title = info.name
        summary = info.summary
    }
}
