// swift-tools-version: 6.0
import PackageDescription

let package = Package(
    name: "CrossfitterCore",
    platforms: [.iOS(.v18), .watchOS(.v11), .macOS(.v15)],
    products: [.library(name: "CrossfitterCore", targets: ["CrossfitterCore"])],
    targets: [
        .target(name: "CrossfitterCore"),
        .testTarget(name: "CrossfitterCoreTests", dependencies: ["CrossfitterCore"]),
    ]
)
