package app.rafiq.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.rafiq.R
import app.rafiq.domain.Zakat
import java.text.NumberFormat
import java.util.Locale

/** Accepte « 1 250,50 » comme « 1250.50 ». */
internal fun parseAmount(text: String): Double? = text.filterNot { it.isWhitespace() }.replace(',', '.').toDoubleOrNull()

private fun formatAmount(value: Double) = NumberFormat.getNumberInstance(Locale.FRENCH).apply { maximumFractionDigits = 2 }.format(value)

/** Calcul de la zakat. Rien n'est enregistré : ces montants ne regardent que l'utilisateur. */
@Composable
fun ZakatForm(modifier: Modifier = Modifier) {
    var gold by rememberSaveable { mutableStateOf("") }
    var money by rememberSaveable { mutableStateOf("") }
    var metals by rememberSaveable { mutableStateOf("") }
    var goods by rememberSaveable { mutableStateOf("") }
    var debts by rememberSaveable { mutableStateOf("") }
    val amounts = listOf(money, metals, goods, debts).map { if (it.isBlank()) 0.0 else parseAmount(it) }
    // Une saisie illisible ne doit pas compter pour zéro.
    val zakat = if (null in amounts) null else amounts.filterNotNull().let { (m, o, g, d) -> Zakat.of(parseAmount(gold), m, o, g, d) }

    Column(
        modifier.imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(R.string.zakat_intro), Modifier.padding(horizontal = 4.dp))
        Amount(gold, R.string.zakat_gold, R.string.zakat_gold_d) { gold = it }
        Amount(money, R.string.zakat_money, R.string.zakat_money_d) { money = it }
        Amount(metals, R.string.zakat_metals, R.string.zakat_metals_d) { metals = it }
        Amount(goods, R.string.zakat_goods, R.string.zakat_goods_d) { goods = it }
        Amount(debts, R.string.zakat_debts, R.string.zakat_debts_d) { debts = it }
        Panel(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
            Column(Modifier.padding(horizontal = 18.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (zakat == null) Text(stringResource(R.string.zakat_missing))
                else {
                    if (zakat.isDue) {
                        Text(stringResource(R.string.zakat_due), style = MaterialTheme.typography.titleMedium)
                        Text(formatAmount(zakat.amount), style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
                    } else Text(stringResource(R.string.zakat_not_due), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.zakat_detail, formatAmount(zakat.base), formatAmount(zakat.threshold)))
                }
            }
        }
        Notice(stringResource(R.string.zakat_note))
        Small(stringResource(R.string.zakat_source), Modifier.padding(horizontal = 4.dp))
    }
}

@Composable
private fun Amount(text: String, @StringRes label: Int, @StringRes help: Int, onChange: (String) -> Unit) = OutlinedTextField(
    text, { new -> onChange(new.filter { it.isDigit() || it in ",. " }.take(18)) }, Modifier.fillMaxWidth(), singleLine = true,
    label = { Text(stringResource(label)) }, supportingText = { Text(stringResource(help)) },
    isError = text.isNotBlank() && parseAmount(text) == null,
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
)
