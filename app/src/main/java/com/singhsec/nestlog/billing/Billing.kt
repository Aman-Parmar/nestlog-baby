package com.singhsec.nestlog.billing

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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Play Billing 8. Products (create in Play Console, see docs/play/BILLING.md):
 *  - nesthaven_pro_monthly  subscription, base plan monthly, $6.99
 *  - nesthaven_pro_annual   subscription, base plan annual, $39.99, 7-day trial offer
 *  - nesthaven_pro_lifetime one-time, $79.99
 * Prices shown in UI always come from Play at runtime.
 */
object Products {
    const val MONTHLY = "nesthaven_pro_monthly"
    const val ANNUAL = "nesthaven_pro_annual"
    const val LIFETIME = "nesthaven_pro_lifetime"
    val SUBS = listOf(MONTHLY, ANNUAL)
    val ALL = listOf(MONTHLY, ANNUAL, LIFETIME)
}

data class OfferInfo(
    val productId: String,
    val title: String,
    val priceLabel: String,
    val periodLabel: String,
    val hasTrial: Boolean,
    val offerToken: String?
)

/** Pure entitlement/offer decisions, unit-tested without Play. */
internal object BillingLogic {
    /** Pro = any owned product in [Products.ALL] in PURCHASED state (grace/hold still returned). */
    fun isPro(purchases: List<Pair<List<String>, Int>>): Boolean =
        purchases.any { (products, state) ->
            products.any { it in Products.ALL } &&
                state == Purchase.PurchaseState.PURCHASED
        }

    /**
     * Index of offer to surface: annual prefers the trial offer (a 0-price
     * phase), other plans prefer the plain base plan. -1 when no offers.
     */
    fun pickOfferIndex(productId: String, offerPhasePrices: List<List<Long>>): Int {
        if (offerPhasePrices.isEmpty()) return -1
        val idx = if (productId == Products.ANNUAL) {
            offerPhasePrices.indexOfFirst { phases -> phases.any { it == 0L } }
        } else {
            offerPhasePrices.indexOfFirst { phases -> phases.none { it == 0L } }
        }
        return if (idx >= 0) idx else 0
    }

    fun periodLabel(billingPeriod: String?): String = when (billingPeriod) {
        "P1M" -> "per month"
        "P1Y" -> "per year"
        else -> billingPeriod ?: ""
    }
}

data class BillingState(
    val connected: Boolean = false,
    val isPro: Boolean = false,
    val offers: List<OfferInfo> = emptyList(),
    val message: String? = null
)

class BillingManager(context: Context) : PurchasesUpdatedListener {
    private val scope = CoroutineScope(Dispatchers.Main)
    private val _state = MutableStateFlow(BillingState())
    val state: StateFlow<BillingState> = _state

    private var productDetails: Map<String, ProductDetails> = emptyMap()
    private var connecting = false

    private val client: BillingClient = BillingClient.newBuilder(context.applicationContext)
        .setListener(this)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder().enableOneTimeProducts().build()
        )
        .build()

    fun start() {
        if (client.isReady) {
            scope.launch { refresh() }
            return
        }
        if (connecting) return
        connecting = true
        client.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                connecting = false
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    _state.value = _state.value.copy(connected = true)
                    scope.launch { refresh() }
                } else {
                    _state.value = _state.value.copy(
                        connected = false,
                        message = "Google Play billing is unavailable right now."
                    )
                }
            }

            override fun onBillingServiceDisconnected() {
                connecting = false
                _state.value = _state.value.copy(connected = false)
            }
        })
    }

    suspend fun refresh() {
        queryProducts()
        queryEntitlement()
    }

    private suspend fun queryProducts() {
        val subsParams = QueryProductDetailsParams.newBuilder()
            .setProductList(
                Products.SUBS.map {
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(it)
                        .setProductType(BillingClient.ProductType.SUBS)
                        .build()
                }
            ).build()
        val inappParams = QueryProductDetailsParams.newBuilder()
            .setProductList(
                listOf(
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(Products.LIFETIME)
                        .setProductType(BillingClient.ProductType.INAPP)
                        .build()
                )
            ).build()
        val subs = queryProductDetails(subsParams)
        val inapp = queryProductDetails(inappParams)
        if (subs == null && inapp == null) return // transient Play error: keep offers
        val found = productDetails.toMutableMap()
        subs?.forEach { found[it.productId] = it }
        inapp?.forEach { found[it.productId] = it }
        productDetails = found
        _state.value = _state.value.copy(offers = found.values.map { toOffer(it) }
            .sortedBy { Products.ALL.indexOf(it.productId) })
    }

    private suspend fun queryProductDetails(
        params: QueryProductDetailsParams
    ): List<ProductDetails>? = suspendCancellableCoroutine { cont ->
        if (!client.isReady) {
            cont.resume(null)
            return@suspendCancellableCoroutine
        }
        client.queryProductDetailsAsync(params) { result, details ->
            if (cont.isActive) {
                cont.resume(
                    if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                        details.productDetailsList
                    } else null
                )
            }
        }
    }

    /**
     * Annual must surface the 7-day-trial offer when Play returns several
     * offers; other plans prefer the plain base-plan offer (no trial phase).
     */
    private fun pickOffer(details: ProductDetails) =
        details.subscriptionOfferDetails?.let { offers ->
            val idx = BillingLogic.pickOfferIndex(
                details.productId,
                offers.map { offer ->
                    offer.pricingPhases.pricingPhaseList.map { it.priceAmountMicros }
                }
            )
            offers.getOrNull(idx)
        }

    private fun toOffer(details: ProductDetails): OfferInfo {
        return if (details.productType == BillingClient.ProductType.SUBS) {
            val offer = pickOffer(details)
            val phases = offer?.pricingPhases?.pricingPhaseList.orEmpty()
            val paidPhase = phases.lastOrNull()
            val hasTrial = phases.any { it.priceAmountMicros == 0L }
            OfferInfo(
                productId = details.productId,
                title = details.name,
                priceLabel = paidPhase?.formattedPrice ?: "",
                periodLabel = BillingLogic.periodLabel(paidPhase?.billingPeriod),
                hasTrial = hasTrial,
                offerToken = offer?.offerToken
            )
        } else {
            OfferInfo(
                productId = details.productId,
                title = details.name,
                priceLabel = details.oneTimePurchaseOfferDetails?.formattedPrice ?: "",
                periodLabel = "one-time, yours for good",
                hasTrial = false,
                offerToken = null
            )
        }
    }

    /** Entitlement = any owned, purchased Pro product (subs in grace/hold still returned by Play). */
    suspend fun queryEntitlement() {
        val subs = queryPurchases(BillingClient.ProductType.SUBS)
        val inapp = queryPurchases(BillingClient.ProductType.INAPP)
        // A transient Play failure must not strip Pro from a paying parent.
        if (subs == null || inapp == null) return
        val owned = subs + inapp
        val proPurchases = owned.filter { p ->
            BillingLogic.isPro(listOf(p.products to p.purchaseState))
        }
        proPurchases.filter { !it.isAcknowledged }.forEach { acknowledge(it) }
        _state.value = _state.value.copy(
            isPro = BillingLogic.isPro(owned.map { it.products to it.purchaseState })
        )
    }

    private suspend fun queryPurchases(type: String): List<Purchase>? =
        suspendCancellableCoroutine { cont ->
            if (!client.isReady) {
                cont.resume(null)
                return@suspendCancellableCoroutine
            }
            val params = QueryPurchasesParams.newBuilder().setProductType(type).build()
            client.queryPurchasesAsync(params) { result, purchases ->
                if (cont.isActive) {
                    cont.resume(
                        if (result.responseCode == BillingClient.BillingResponseCode.OK) purchases
                        else null
                    )
                }
            }
        }

    private fun acknowledge(purchase: Purchase) {
        val params = AcknowledgePurchaseParams.newBuilder()
            .setPurchaseToken(purchase.purchaseToken)
            .build()
        client.acknowledgePurchase(params) { }
    }

    fun purchase(activity: Activity, productId: String) {
        val details = productDetails[productId]
        if (details == null) {
            _state.value = _state.value.copy(
                message = "This plan is not available yet. Check your connection to Google Play and try again."
            )
            start()
            return
        }
        val productParams = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(details)
        if (details.productType == BillingClient.ProductType.SUBS) {
            val token = pickOffer(details)?.offerToken
            if (token != null) productParams.setOfferToken(token)
        }
        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productParams.build()))
            .build()
        val result = client.launchBillingFlow(activity, flowParams)
        if (result.responseCode != BillingClient.BillingResponseCode.OK) {
            _state.value = _state.value.copy(message = "Could not start checkout (${result.debugMessage}).")
        }
    }

    override fun onPurchasesUpdated(result: BillingResult, purchases: MutableList<Purchase>?) {
        when (result.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                purchases?.filter {
                    it.purchaseState == Purchase.PurchaseState.PURCHASED && !it.isAcknowledged
                }?.forEach { acknowledge(it) }
                scope.launch { queryEntitlement() }
            }
            BillingClient.BillingResponseCode.USER_CANCELED -> Unit
            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED ->
                scope.launch { queryEntitlement() }
            else -> _state.value = _state.value.copy(
                message = "Purchase did not complete (${result.debugMessage}). You have not been charged by Nesthaven."
            )
        }
    }

    fun clearMessage() {
        _state.value = _state.value.copy(message = null)
    }
}
