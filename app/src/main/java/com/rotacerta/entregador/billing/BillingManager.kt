package com.rotacerta.entregador.billing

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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Única fonte de verdade sobre "este usuário pode usar o app?": só com assinatura ativa no
 * Google Play. Não existe teste grátis nem liberação por variante de build.
 *
 * A única assinatura à venda é a anual. O ID mensal antigo continua valendo como acesso
 * pra quem já assinou antes (o Google continua cobrando essas pessoas até elas cancelarem).
 */
object BillingManager {

    /** Precisa existir no Play Console com este ID, com um plano básico de 1 ano. */
    const val PRO_ANNUAL_PRODUCT_ID = "flex_otimizador_pro_anual"

    /** Não é mais vendido; só reconhecido pra quem já é assinante. Não remover. */
    private const val LEGACY_MONTHLY_PRODUCT_ID = "flex_otimizador_pro_mensal"

    private val ENTITLED_PRODUCT_IDS = setOf(PRO_ANNUAL_PRODUCT_ID, LEGACY_MONTHLY_PRODUCT_ID)

    private var billingClient: BillingClient? = null
    private var annualProductDetails: ProductDetails? = null

    /** null = ainda consultando o Google Play. */
    private val _isPro = MutableStateFlow<Boolean?>(null)
    val isPro: StateFlow<Boolean?> = _isPro

    private val _annualPriceLabel = MutableStateFlow<String?>(null)
    val annualPriceLabel: StateFlow<String?> = _annualPriceLabel

    fun initialize(context: Context) {
        if (billingClient != null) return

        val purchasesListener = PurchasesUpdatedListener { billingResult, purchases ->
            when (billingResult.responseCode) {
                BillingClient.BillingResponseCode.OK -> {
                    val active = purchases.orEmpty().filter { isActive(it) }
                    if (active.isNotEmpty()) _isPro.value = true
                    active.forEach { acknowledge(it) }
                }
                BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> refresh()
            }
        }

        billingClient = BillingClient.newBuilder(context.applicationContext)
            .setListener(purchasesListener)
            .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
            // Na Billing Library 8+ a reconexão automática só acontece se for ligada aqui.
            .enableAutoServiceReconnection()
            .build()

        connect()
    }

    /**
     * Reconsulta a assinatura no Google Play. Chamado sempre que o app volta pra tela, pra
     * cortar o acesso de quem teve a assinatura encerrada ou reembolsada.
     */
    fun refresh() {
        val client = billingClient ?: return
        if (client.isReady) {
            queryPurchases()
            if (annualProductDetails == null) queryProductDetails()
        } else {
            connect()
        }
    }

    private fun connect() {
        val client = billingClient ?: return
        if (client.connectionState == BillingClient.ConnectionState.CONNECTING) return

        client.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(billingResult: BillingResult) {
                if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                    queryProductDetails()
                    queryPurchases()
                } else if (_isPro.value == null) {
                    _isPro.value = false
                }
            }
            override fun onBillingServiceDisconnected() {
                // Reconexão automática ligada no builder.
            }
        })
    }

    private fun queryProductDetails() {
        val products = listOf(
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(PRO_ANNUAL_PRODUCT_ID)
                .setProductType(BillingClient.ProductType.SUBS)
                .build()
        )
        val params = QueryProductDetailsParams.newBuilder().setProductList(products).build()

        billingClient?.queryProductDetailsAsync(params) { billingResult, result ->
            if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                val details = result.productDetailsList.firstOrNull { it.productId == PRO_ANNUAL_PRODUCT_ID }
                annualProductDetails = details
                _annualPriceLabel.value = details?.let { annualBaseOffer(it) }
                    ?.pricingPhases?.pricingPhaseList
                    ?.firstOrNull { it.billingPeriod == "P1Y" }
                    ?.formattedPrice
            }
        }
    }

    /**
     * Só o plano básico anual (offerId nulo). Assim nenhuma oferta com teste grátis ou
     * desconto criada no Play Console é aplicada por engano.
     */
    private fun annualBaseOffer(details: ProductDetails) =
        details.subscriptionOfferDetails?.firstOrNull { offer ->
            offer.offerId == null &&
                offer.pricingPhases.pricingPhaseList.any { it.billingPeriod == "P1Y" }
        }

    /** Abre a tela de assinatura do Google Play. Retorna false se não deu pra abrir. */
    fun launchPurchase(activity: Activity): Boolean {
        val client = billingClient ?: return false
        val details = annualProductDetails ?: return false
        val offerToken = annualBaseOffer(details)?.offerToken ?: return false

        val productParams = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(details)
            .setOfferToken(offerToken)
            .build()
        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productParams))
            .build()
        return client.launchBillingFlow(activity, flowParams).responseCode ==
            BillingClient.BillingResponseCode.OK
    }

    private fun queryPurchases() {
        val params = QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.SUBS).build()
        billingClient?.queryPurchasesAsync(params) { billingResult, purchases ->
            if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                val active = purchases.filter { isActive(it) }
                _isPro.value = active.isNotEmpty()
                active.forEach { acknowledge(it) }
            } else if (_isPro.value == null) {
                _isPro.value = false
            }
        }
    }

    private fun isActive(purchase: Purchase) =
        purchase.purchaseState == Purchase.PurchaseState.PURCHASED &&
            purchase.products.any { it in ENTITLED_PRODUCT_IDS }

    /** Sem a confirmação, o Google reembolsa a compra automaticamente depois de 3 dias. */
    private fun acknowledge(purchase: Purchase) {
        if (purchase.isAcknowledged) return
        val params = AcknowledgePurchaseParams.newBuilder()
            .setPurchaseToken(purchase.purchaseToken)
            .build()
        billingClient?.acknowledgePurchase(params) { }
    }
}
