package dev.kirie.launcher.billing

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import dev.kirie.launcher.BuildConfig
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Connected now: isReady says true before that when auto-reconnection is on. */
private val BillingClient.connected: Boolean
    get() = connectionState == BillingClient.ConnectionState.CONNECTED

/** How Google Play's shop answered. */
enum class Shop { LOADING, READY, UNAVAILABLE }

data class UltimateState(
    val owned: Boolean = false,
    /** The price as Google Play writes it, once it has said. */
    val price: String? = null,
    /** Paid in a way that takes a while (cash, for one): not owned yet. */
    val pending: Boolean = false,
    val shop: Shop = Shop.LOADING,
)

/**
 * Kirie Ultimate: one one-time purchase through Google Play. There are no accounts and no server.
 * Google Play says who owns it, and the last answer is kept on the phone for when it can't be asked.
 *
 * A test (debug) build never talks to Play: there Buy unlocks without paying, so that it can be tried.
 * Release builds, the ones people get, have no such way in.
 */
class Ultimate private constructor(private val app: Context) : PurchasesUpdatedListener {
    // Not backed up: a new phone asks Google Play again, and a copied file unlocks nothing.
    private val marker = File(app.noBackupFilesDir, "ultimate")
    private val _state = MutableStateFlow(
        UltimateState(owned = marker.exists(), shop = if (BuildConfig.DEBUG) Shop.READY else Shop.LOADING),
    )
    val state: StateFlow<UltimateState> = _state.asStateFlow()
    val owned: Boolean get() = _state.value.owned

    private var client: BillingClient? = null
    private var details: ProductDetails? = null
    private var checkedAt = 0L
    private val ackHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private val acknowledging = HashSet<String>()

    /**
     * Asks Play again. Once bought, at most once an hour unless [force]; until then every time, as a
     * code can be redeemed or a purchase made in the Play Store while Kirie waits behind it.
     */
    fun refresh(force: Boolean = false) {
        if (BuildConfig.DEBUG) return
        val billing = client ?: BillingClient.newBuilder(app)
            .setListener(this)
            .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
            .enableAutoServiceReconnection()
            .build()
            .also { client = it }
        // With auto-reconnection on, isReady is true before any connection exists, so the real state
        // decides: only a connected client is asked, and a new one is connected first.
        when (billing.connectionState) {
            BillingClient.ConnectionState.CONNECTED -> {
                val stale = System.currentTimeMillis() - checkedAt > HOUR
                if (force || stale || !owned || _state.value.pending || details == null) query(billing)
                return
            }
            BillingClient.ConnectionState.CONNECTING -> return
            else -> Unit
        }
        billing.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                if (result.responseCode == BillingClient.BillingResponseCode.OK) query(billing)
                else _state.update { it.copy(shop = Shop.UNAVAILABLE) }
            }

            override fun onBillingServiceDisconnected() = Unit
        })
    }

    private fun query(billing: BillingClient) {
        val product = QueryProductDetailsParams.Product.newBuilder()
            .setProductId(PRODUCT)
            .setProductType(BillingClient.ProductType.INAPP)
            .build()
        billing.queryProductDetailsAsync(QueryProductDetailsParams.newBuilder().setProductList(listOf(product)).build()) { result, answer ->
            val found = answer.productDetailsList.firstOrNull { it.productId == PRODUCT }
            if (result.responseCode == BillingClient.BillingResponseCode.OK && found != null) {
                details = found
                _state.update { it.copy(price = offer(found)?.formattedPrice, shop = Shop.READY) }
            } else {
                _state.update { it.copy(shop = Shop.UNAVAILABLE) }
            }
        }
        val owned = QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build()
        billing.queryPurchasesAsync(owned) { result, purchases ->
            if (result.responseCode != BillingClient.BillingResponseCode.OK) return@queryPurchasesAsync
            checkedAt = System.currentTimeMillis()
            val mine = purchases.filter { isOurs(it) }
            val bought = mine.firstOrNull { it.purchaseState == Purchase.PurchaseState.PURCHASED }
            // The whole list: one that isn't in it was refunded, or belongs to another Google account.
            setOwned(bought != null)
            _state.update { it.copy(pending = bought == null && mine.any { p -> p.purchaseState == Purchase.PurchaseState.PENDING }) }
            bought?.let(::acknowledge)
        }
    }

    /** Opens Google Play's payment sheet. The answer arrives in [state]; a text comes back when it can't open. */
    fun buy(activity: Activity): String? {
        if (BuildConfig.DEBUG) {
            setOwned(true)
            return null
        }
        val billing = client
        val product = details
        val token = product?.let { offer(it)?.offerToken }
        if (billing == null || !billing.connected || product == null) {
            refresh(force = true)
            return "Google Play can't sell this right now. It needs Kirie installed from Google Play and a connection."
        }
        val line = BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(product)
        if (!token.isNullOrEmpty()) line.setOfferToken(token)
        val result = billing.launchBillingFlow(
            activity,
            BillingFlowParams.newBuilder().setProductDetailsParamsList(listOf(line.build())).build(),
        )
        return when (result.responseCode) {
            BillingClient.BillingResponseCode.OK -> null
            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> {
                refresh(force = true)
                null
            }
            else -> "Google Play couldn't open the payment. Try again in a moment."
        }
    }

    override fun onPurchasesUpdated(result: BillingResult, purchases: MutableList<Purchase>?) {
        if (result.responseCode == BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED) return refresh(force = true)
        if (result.responseCode != BillingClient.BillingResponseCode.OK) return
        val mine = purchases.orEmpty().filter { isOurs(it) }
        mine.firstOrNull { it.purchaseState == Purchase.PurchaseState.PURCHASED }?.let {
            setOwned(true)
            _state.update { s -> s.copy(pending = false) }
            acknowledge(it)
            return
        }
        if (mine.any { it.purchaseState == Purchase.PurchaseState.PENDING }) _state.update { it.copy(pending = true) }
    }

    @Suppress("DEPRECATION")
    private fun isOurs(purchase: Purchase) = PRODUCT in purchase.products

    private fun offer(product: ProductDetails) =
        product.oneTimePurchaseOfferDetailsList?.firstOrNull() ?: product.oneTimePurchaseOfferDetails

    /** Play refunds a purchase that isn't acknowledged within three days. */
    private fun acknowledge(purchase: Purchase) {
        if (purchase.isAcknowledged) return
        ackHandler.post {
            if (acknowledging.add(purchase.purchaseToken)) acknowledgeToken(purchase.purchaseToken, 0)
        }
    }

    private fun acknowledgeToken(token: String, attempt: Int) {
        val billing = client
        if (billing == null || !billing.connected) {
            retryAcknowledgement(token, attempt, transient = true)
            return
        }
        val params = AcknowledgePurchaseParams.newBuilder().setPurchaseToken(token).build()
        billing.acknowledgePurchase(params) { result ->
            ackHandler.post {
                when (result.responseCode) {
                    BillingClient.BillingResponseCode.OK -> acknowledging.remove(token)
                    BillingClient.BillingResponseCode.NETWORK_ERROR,
                    BillingClient.BillingResponseCode.SERVICE_DISCONNECTED,
                    BillingClient.BillingResponseCode.SERVICE_UNAVAILABLE,
                    BillingClient.BillingResponseCode.ERROR -> retryAcknowledgement(token, attempt, transient = true)
                    else -> retryAcknowledgement(token, attempt, transient = false)
                }
            }
        }
    }

    private fun retryAcknowledgement(token: String, attempt: Int, transient: Boolean) {
        // Query Play again on resume if retries cannot finish. An unacknowledged purchase is
        // returned again by Play, including after a process restart.
        checkedAt = 0L
        if (transient && attempt < 4) {
            ackHandler.postDelayed({ acknowledgeToken(token, attempt + 1) }, 5_000L shl attempt)
        } else {
            acknowledging.remove(token)
            android.util.Log.w("KirieBilling", "Purchase acknowledgement did not finish")
        }
    }

    private fun setOwned(owned: Boolean) {
        runCatching { if (owned) marker.createNewFile() else marker.delete() }
        _state.update { it.copy(owned = owned) }
    }

    /** For tests of the screens. */
    internal fun setForTest(owned: Boolean) = setOwned(owned)

    companion object {
        /** The product's id in the Play Console. */
        const val PRODUCT = "kirie_ultimate"
        private const val HOUR = 60 * 60 * 1000L

        @Volatile private var instance: Ultimate? = null

        fun get(context: Context): Ultimate = instance ?: synchronized(this) {
            instance ?: Ultimate(context.applicationContext).also { instance = it }
        }

        /** Robolectric gives every test a new app, and this must not outlive it. */
        internal fun forgetForTest() {
            instance = null
        }
    }
}
