import Foundation
import StoreKit
import ComposeApp

/// Native iOS StoreKit 2 implementation backing `BillingPlatformBridge.ios.kt`.
final class StoreKit2Bridge: NSObject, IosStoreKit2Delegate {

    func purchase(
        productId: String,
        onComplete: @escaping (KotlinBoolean, String?, String?, String?) -> Void
    ) {
        Task {
            do {
                let products = try await Product.products(for: [productId])
                guard let product = products.first else {
                    onComplete(false, productId, nil, "Product '\(productId)' not found in App Store Connect.")
                    return
                }

                let result = try await product.purchase()
                switch result {
                case .success(let verification):
                    switch verification {
                    case .verified(let transaction):
                        let jws = verification.jwsRepresentation
                        await transaction.finish()
                        onComplete(true, transaction.productID, jws, nil)
                    case .unverified(_, let error):
                        onComplete(false, productId, nil, "Unverified App Store transaction: \(error.localizedDescription)")
                    }
                case .userCancelled:
                    onComplete(false, productId, nil, "Purchase canceled.")
                case .pending:
                    onComplete(false, productId, nil, "Purchase is pending App Store approval.")
                @unknown default:
                    onComplete(false, productId, nil, "Unknown App Store purchase state.")
                }
            } catch {
                onComplete(false, productId, nil, error.localizedDescription)
            }
        }
    }

    func restore(
        onComplete: @escaping (KotlinBoolean, String?, String?, String?) -> Void
    ) {
        Task {
            do {
                try await AppStore.sync()
                for await entitlement in Transaction.currentEntitlements {
                    if case .verified(let tx) = entitlement,
                       tx.productID == "hisword_sync_monthly" || tx.productID == "hisword_sync_yearly",
                       tx.revocationDate == nil {
                        onComplete(true, tx.productID, entitlement.jwsRepresentation, nil)
                        return
                    }
                }
                onComplete(false, nil, nil, "No active App Store subscription found.")
            } catch {
                onComplete(false, nil, nil, error.localizedDescription)
            }
        }
    }
}
