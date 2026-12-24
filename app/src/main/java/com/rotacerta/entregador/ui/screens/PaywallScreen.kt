package com.rotacerta.entregador.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.rotacerta.entregador.ui.theme.Accent
import com.rotacerta.entregador.ui.theme.Bg
import com.rotacerta.entregador.ui.theme.Muted
import com.rotacerta.entregador.ui.theme.TextMain

/**
 * Tela cheia mostrada a quem não tem assinatura ativa. Bloqueia o app inteiro.
 * [annualPriceLabel] nulo = o plano ainda não foi carregado do Google Play.
 */
@Composable
fun PaywallScreen(
    annualPriceLabel: String?,
    isPurchasing: Boolean,
    onSubscribeClick: () -> Unit,
    onRefreshClick: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().background(Bg),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                Icons.Default.WorkspacePremium,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = Accent
            )
            Spacer(Modifier.height(16.dp))
            Text(
                "Assine o Flex Pro",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                color = TextMain
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Plano anual pra organizar suas entregas, otimizar rotas e acompanhar seus ganhos.",
                style = MaterialTheme.typography.bodyMedium,
                color = Muted,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(24.dp))

            BenefitLine("Otimização automática de rota")
            BenefitLine("Mapa com edição de sequência")
            BenefitLine("Leitor de CEP e código de rastreio")
            BenefitLine("Relatório de ganhos e backup dos seus dados")

            Spacer(Modifier.height(28.dp))
            Button(
                onClick = if (annualPriceLabel != null) onSubscribeClick else onRefreshClick,
                enabled = !isPurchasing,
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                if (isPurchasing) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    Text(
                        if (annualPriceLabel != null) "Assinar • $annualPriceLabel/ano" else "Tentar carregar o plano",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            Text(
                if (annualPriceLabel != null)
                    "Cobrança de $annualPriceLabel por ano, com renovação automática até você cancelar. " +
                        "Cancele quando quiser em Play Store > Pagamentos e assinaturas."
                else "Verifique sua internet e se está conectado à sua conta Google na Play Store.",
                style = MaterialTheme.typography.labelSmall,
                color = Muted,
                textAlign = TextAlign.Center
            )
            TextButton(onClick = onRefreshClick) { Text("Já sou assinante") }
        }
    }
}

@Composable
private fun BenefitLine(text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
    ) {
        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Accent, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = TextMain)
    }
}
