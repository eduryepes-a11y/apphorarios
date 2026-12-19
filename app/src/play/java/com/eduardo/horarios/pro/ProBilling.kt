package com.eduardo.horarios.pro

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Variante Google Play: «Horaria Pro» de pago único (Pro para siempre).
 * El precio (4,99 €) se configura en Play Console, en el producto único [PRODUCT_ID]. Aquí solo se lee
 * lo que diga Google. La suscripción mensual de antes ([LEGACY_SUBSCRIPTION_ID]) también da Pro, por si
 * a alguien le queda una activa.
 *
 * - Al abrir la app y al volver a ella se consulta si hay compra de Pro ([refresh]).
 * - Si Google Play no contesta, se mantiene lo último que se supo (no se bloquea a quien paga).
 * - Las compras se confirman (acknowledge): si no, Google las devuelve a los 3 días.
 *
 * Usa Play Billing Library 8 con las funciones de siempre (con «listener»), sin extensiones de Kotlin.
 */
object ProBilling : PurchasesUpdatedListener {
    /** Id del producto único en Play Console. */
    const val PRODUCT_ID = "horaria_pro_lifetime"
    /** Suscripción mensual de antes: ya no se vende, pero si alguien la tiene activa sigue dando Pro. */
    const val LEGACY_SUBSCRIPTION_ID = "horarios_pro"
    private val PRO_PRODUCTS = setOf(PRODUCT_ID, LEGACY_SUBSCRIPTION_ID)
    const val canPurchase = true
    private const val TAG = "HorariosPro"

    private val _offer = MutableStateFlow<ProOffer?>(null)
    val offer: StateFlow<ProOffer?> = _offer
    private val _status = MutableStateFlow(StoreStatus.CONNECTING)
    val status: StateFlow<StoreStatus> = _status

    private lateinit var appContext: Context
    private var client: BillingClient? = null
    @Volatile private var details: ProductDetails? = null
    @Volatile private var connecting = false
    /** Respuestas seguidas de «no hay compra» mientras se tenía Pro (ver ProRules.confirmsLapse). */
    @Volatile private var negatives = 0
    private val main = Handler(Looper.getMainLooper())

    fun init(context: Context) {
        appContext = context.applicationContext
        client = BillingClient.newBuilder(appContext)
            .setListener(this)
            .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
            // Si Google Play corta la conexión, la librería se vuelve a conectar sola
            .enableAutoServiceReconnection()
            .build()
        connect()
    }

    private fun connect() {
        val c = client ?: return
        if (connecting) return
        connecting = true
        _status.value = StoreStatus.CONNECTING
        c.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                connecting = false
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    _status.value = StoreStatus.READY
                    refresh()
                } else {
                    Log.w(TAG, "Sin conexión con Google Play: ${result.responseCode} ${result.debugMessage}")
                    _status.value = StoreStatus.UNAVAILABLE
                }
            }

            override fun onBillingServiceDisconnected() {
                connecting = false
                _status.value = StoreStatus.UNAVAILABLE
            }
        })
    }

    /** Vuelve a comprobar la compra y el precio (al abrir la app o volver a ella). */
    fun refresh() {
        val c = client ?: return
        if (!c.isReady) {
            connect()
            return
        }
        // 1. ¿Hay compra de Pro? El pago único y, por si acaso, la suscripción de antes
        queryPurchases(c, BillingClient.ProductType.INAPP) { inapp ->
            queryPurchases(c, BillingClient.ProductType.SUBS) { subs ->
                when {
                    inapp == null -> Unit // sin respuesta fiable: se mantiene lo último que se supo
                    subs != null -> handle(inapp + subs)
                    // Si falla la de suscripciones, basta con que el pago único dé Pro
                    ProRules.isEntitled(info(inapp), PRO_PRODUCTS) -> handle(inapp)
                }
            }
        }
        // 2. Precio, para la hoja de Pro
        c.queryProductDetailsAsync(
            QueryProductDetailsParams.newBuilder().setProductList(
                listOf(
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(PRODUCT_ID)
                        .setProductType(BillingClient.ProductType.INAPP)
                        .build()
                )
            ).build()
        ) { result, queryResult ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                val d = queryResult.productDetailsList.firstOrNull { it.productId == PRODUCT_ID }
                details = d
                _offer.value = d?.oneTimePurchaseOfferDetails?.let { ProOffer(price = it.formattedPrice) }
                if (d == null) Log.w(TAG, "El producto $PRODUCT_ID no está en Play Console (o no está activo)")
            }
        }
    }

    /** Compras de un tipo ([type]); null si Google Play no ha dado una respuesta fiable. */
    private fun queryPurchases(c: BillingClient, type: String, onResult: (List<Purchase>?) -> Unit) {
        c.queryPurchasesAsync(QueryPurchasesParams.newBuilder().setProductType(type).build()) { result, purchases ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                onResult(purchases)
            } else {
                Log.w(TAG, "No se pudieron consultar las compras ($type): ${result.responseCode} ${result.debugMessage}")
                onResult(null)
            }
        }
    }

    /** Abre la compra de Google Play. Devuelve false si aún no se puede (sin conexión o sin producto). */
    fun launchPurchase(activity: Activity): Boolean {
        val c = client ?: return false
        val d = details ?: return false.also { refresh() }
        val params = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(
                listOf(
                    BillingFlowParams.ProductDetailsParams.newBuilder()
                        .setProductDetails(d)
                        .build()
                )
            )
            .build()
        val result = c.launchBillingFlow(activity, params)
        if (result.responseCode != BillingClient.BillingResponseCode.OK) {
            Log.w(TAG, "No se pudo abrir la compra: ${result.responseCode} ${result.debugMessage}")
        }
        return result.responseCode == BillingClient.BillingResponseCode.OK
    }

    override fun onPurchasesUpdated(result: BillingResult, purchases: MutableList<Purchase>?) {
        when (result.responseCode) {
            BillingClient.BillingResponseCode.OK -> if (purchases != null) handle(purchases)
            // Ya la tenía (por ejemplo, comprada en otro móvil): se vuelve a leer
            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> refresh()
            else -> Unit // cancelada por el usuario o error: no cambia nada
        }
    }

    private fun handle(purchases: List<Purchase>) {
        val c = client ?: return
        val info = info(purchases)
        for (i in ProRules.needsAcknowledge(info, PRO_PRODUCTS)) {
            c.acknowledgePurchase(
                AcknowledgePurchaseParams.newBuilder().setPurchaseToken(purchases[i].purchaseToken).build()
            ) { r ->
                if (r.responseCode != BillingClient.BillingResponseCode.OK) {
                    Log.w(TAG, "No se pudo confirmar la compra (se reintenta al volver a la app): ${r.responseCode}")
                }
            }
        }
        val entitled = ProRules.isEntitled(info, PRO_PRODUCTS)
        val state = Pro.state.value
        when {
            entitled -> {
                negatives = 0
                Pro.update(appContext, true)
            }
            // No tenía Pro (o no se sabía): nada que quitar
            !state.active || !state.known -> {
                negatives = 0
                Pro.update(appContext, false)
            }
            else -> {
                // Tenía Pro y Google dice que no: se confirma otra vez antes de quitarlo
                negatives++
                if (ProRules.confirmsLapse(negatives)) {
                    negatives = 0
                    Pro.update(appContext, false)
                } else {
                    main.postDelayed({ refresh() }, 5_000)
                }
            }
        }
    }

    private fun info(purchases: List<Purchase>) = purchases.map {
        ProRules.PurchaseInfo(
            products = it.products,
            purchased = it.purchaseState == Purchase.PurchaseState.PURCHASED,
            acknowledged = it.isAcknowledged,
        )
    }
}
