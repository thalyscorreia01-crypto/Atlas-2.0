package com.atlasfinance.app.util

import com.atlasfinance.app.data.local.entity.TransactionEntity
import java.util.Calendar
import kotlin.math.abs

/**
 * Importação de extrato do banco (1.5.0): o "Open Finance possível"
 * sem instituição regulada nem agregador pago. A pessoa exporta o
 * extrato do app do banco (OFX ou CSV) e importa aqui; tudo é lido
 * e processado NESTE aparelho, o arquivo nunca sai daqui.
 *
 * PDF não é aceito: sem biblioteca pesada não dá para ler PDF de
 * banco com segurança (cada banco monta o seu), então a tela explica
 * e pede OFX/CSV, que todo banco exporta.
 */
object StatementImport {

    data class Imported(
        val date: Long,
        /** INCOME, EXPENSE ou TRANSFER (pagamento de fatura). */
        val type: String,
        val amount: Double,
        val description: String,
        val category: String,
        val externalId: String? = null
    ) {
        fun toTransaction(cardName: String? = null): TransactionEntity =
            TransactionEntity(
                type = type,
                amount = amount,
                description = description,
                category = category,
                date = date,
                accountOrCard = if (type == Ledger.TYPE_TRANSFER) {
                    cardName
                } else {
                    null
                },
                reviewed = true,
                notes = "Importado do extrato do banco" +
                    (externalId?.let { " (id $it)" } ?: "")
            )
    }

    data class Parsed(
        val items: List<Imported>,
        /** Saldo final do extrato, quando o arquivo traz. */
        val statementBalance: Double? = null,
        val statementBalanceDate: Long? = null,
        val format: String
    )

    data class PreviewItem(val item: Imported, val duplicate: Boolean)

    data class Preview(
        val items: List<PreviewItem>,
        val statementBalance: Double?,
        val statementBalanceDate: Long?,
        val format: String
    ) {
        val newCount: Int get() = items.count { !it.duplicate }
        val duplicateCount: Int get() = items.count { it.duplicate }
        val summary: String
            get() = "Achei ${items.size} movimentações: " +
                "$newCount novas, $duplicateCount já existiam."
    }

    fun parse(
        content: String,
        history: List<TransactionEntity> = emptyList()
    ): Parsed {
        val trimmed = content.trim()
        require(trimmed.isNotEmpty()) { "Arquivo vazio" }
        require(!trimmed.startsWith("%PDF")) {
            "PDF de extrato o Atlas não lê com segurança. " +
                "Exporte em OFX ou CSV no app do banco — todo banco tem essa opção."
        }
        val upper = trimmed.uppercase()
        return if (upper.contains("<OFX") || upper.contains("<STMTTRN") ||
            upper.contains("OFXHEADER")
        ) {
            parseOfx(trimmed, history)
        } else {
            parseCsv(trimmed, history)
        }
    }

    /** Prévia com duplicados marcados contra o que já existe. */
    fun preview(
        parsed: Parsed,
        existing: List<TransactionEntity>
    ): Preview {
        val seen = existing.toMutableList()
        val items = parsed.items.sortedBy { it.date }.map { item ->
            val duplicate = seen.any { isDuplicate(item, it) }
            if (!duplicate) seen += item.toTransaction()
            PreviewItem(item, duplicate)
        }
        return Preview(
            items, parsed.statementBalance,
            parsed.statementBalanceDate, parsed.format
        )
    }

    /**
     * Duplicado: mesmo tipo e valor, data a até 2 dias, e descrição
     * parecida — ou lançamento de notificação (descrição genérica) no
     * mesmo valor/dia, que é justamente o que a importação reconcilia.
     */
    fun isDuplicate(item: Imported, existing: TransactionEntity): Boolean {
        // FITID do OFX é o identificador estável: mesmo id = mesmo
        // lançamento, sem depender de descrição.
        val externalId = item.externalId
        if (!externalId.isNullOrBlank() &&
            existing.notes?.contains("(id $externalId)") == true
        ) {
            return true
        }
        if (item.type != existing.type) return false
        if (!Ledger.sameMoney(item.amount, existing.amount)) return false
        val days = abs(item.date - existing.date) /
            FinanceInsights.DAY_MS
        if (days > 2) return false
        val a = FinanceInsights.normalizeText(item.description)
        val b = FinanceInsights.normalizeText(existing.description)
        if (a.isNotBlank() && b.isNotBlank() &&
            (a.contains(b) || b.contains(a))
        ) {
            return true
        }
        val stop = setOf(
            "pix", "enviado", "recebido", "pagamento", "compra",
            "boleto", "debito", "credito", "cartao"
        )
        val tokensA = a.split(" ")
            .filter { it.length >= 4 && it !in stop }.toSet()
        val tokensB = b.split(" ")
            .filter { it.length >= 4 && it !in stop }.toSet()
        val common = tokensA.intersect(tokensB)
        if (common.isNotEmpty() &&
            common.size * 2 >= minOf(tokensA.size, tokensB.size)
        ) {
            return true
        }
        // Notificação genérica reconcilia só no mesmo dia e com
        // categoria genérica do listener.
        return existing.isFromNotification && days <= 1 &&
            existing.category in Automation.GENERIC_CATEGORIES
    }

    // --- OFX ---

    private fun parseOfx(
        content: String,
        history: List<TransactionEntity>
    ): Parsed {
        val items = mutableListOf<Imported>()
        val blocks = content.split(
            Regex("(?i)<STMTTRN>")
        ).drop(1)
        for (block in blocks) {
            val body = block.substringBefore("</STMTTRN>", block)
                .substringBefore("<STMTTRN>", block)
            val amount = tag(body, "TRNAMT")?.let { parseOfxAmount(it) }
                ?: continue
            val date = tag(body, "DTPOSTED")?.let { parseOfxDate(it) }
                ?: continue
            val description = listOfNotNull(
                tag(body, "NAME"), tag(body, "MEMO"), tag(body, "PAYEE")
            ).firstOrNull { it.isNotBlank() }?.trim()
                ?: "Movimentação do extrato"
            items += imported(date, amount, description, history, tag(body, "FITID"))
        }
        require(items.isNotEmpty()) {
            "Não achei movimentações nesse OFX. Confira se exportou o extrato da conta."
        }
        val balanceBlock = content.substringAfter("<LEDGERBAL>", "")
            .ifBlank { content.substringAfter("<AVAILBAL>", "") }
        val balance = tag(balanceBlock, "BALAMT")?.let { parseOfxAmount(it) }
        val balanceDate = tag(balanceBlock, "DTASOF")?.let { parseOfxDate(it) }
        return Parsed(items, balance, balanceDate, "OFX")
    }

    private fun tag(body: String, name: String): String? {
        // OFX clássico: <TAG>valor (sem fechar). OFX XML: <TAG>valor</TAG>.
        val regex = Regex(
            "(?i)<$name>([^<\\r\\n]+)"
        )
        return regex.find(body)?.groupValues?.get(1)?.trim()
            ?.takeIf { it.isNotEmpty() }
    }

    private fun parseOfxDate(raw: String): Long? {
        val digits = raw.filter { it.isDigit() }
        if (digits.length < 8) return null
        val year = digits.substring(0, 4).toIntOrNull() ?: return null
        val month = digits.substring(4, 6).toIntOrNull() ?: return null
        val day = digits.substring(6, 8).toIntOrNull() ?: return null
        if (month !in 1..12 || day !in 1..31) return null
        return Calendar.getInstance().apply {
            clear()
            set(year, month - 1, day, 12, 0, 0)
        }.timeInMillis
    }

    // --- CSV ---

    private fun parseCsv(
        content: String,
        history: List<TransactionEntity>
    ): Parsed {
        val lines = content.lines().map { it.trim() }
            .filter { it.isNotEmpty() }
        require(lines.size >= 2) {
            "Não reconheci esse arquivo. Exporte o extrato em OFX ou CSV no app do banco."
        }
        val delimiter = listOf(';', '\t', ',').maxByOrNull { d ->
            lines.first().count { it == d }
        } ?: ';'
        val header = splitCsvLine(lines.first(), delimiter)
            .map { FinanceInsights.normalizeText(it) }
        fun column(vararg names: String): Int =
            header.indexOfFirst { h -> names.any { h.contains(it) } }
        val dateCol = column("data", "date")
        val descCol = column(
            "descricao", "historico", "lancamento", "memo", "nome",
            "description", "detalhe"
        )
        val amountCol = column("valor", "amount", "quantia")
        val balanceCol = column("saldo", "balance")
        require(dateCol >= 0 && amountCol >= 0) {
            "Esse CSV não tem coluna de data e valor reconhecível. " +
                "Tente exportar em OFX, que funciona em todo banco."
        }
        val items = mutableListOf<Imported>()
        var balance: Double? = null
        var balanceDate: Long? = null
        for (line in lines.drop(1)) {
            val cells = splitCsvLine(line, delimiter)
            if (cells.size <= maxOf(dateCol, amountCol)) continue
            val date = parseCsvDate(cells[dateCol]) ?: continue
            val amount = parseAmount(cells[amountCol]) ?: continue
            if (amount == 0.0) continue
            val description = if (descCol >= 0 && descCol < cells.size) {
                cells[descCol].trim()
            } else {
                "Movimentação do extrato"
            }.ifBlank { "Movimentação do extrato" }
            // Linha de saldo do dia não é movimentação.
            val normalizedDesc = FinanceInsights.normalizeText(description)
            if (normalizedDesc.startsWith("saldo")) {
                balance = amount
                balanceDate = date
                continue
            }
            items += imported(date, amount, description, history, null)
            if (balanceCol >= 0 && balanceCol < cells.size) {
                parseAmount(cells[balanceCol])?.let {
                    if (balanceDate == null || date >= balanceDate!!) {
                        balance = it
                        balanceDate = date
                    }
                }
            }
        }
        require(items.isNotEmpty()) {
            "Não achei movimentações nesse CSV. Confira o período exportado."
        }
        return Parsed(items, balance, balanceDate, "CSV")
    }

    private fun splitCsvLine(line: String, delimiter: Char): List<String> {
        val cells = mutableListOf<String>()
        val current = StringBuilder()
        var quoted = false
        for (ch in line) {
            when {
                ch == '"' -> quoted = !quoted
                ch == delimiter && !quoted -> {
                    cells += current.toString().trim()
                    current.clear()
                }
                else -> current.append(ch)
            }
        }
        cells += current.toString().trim()
        return cells
    }

    private fun parseCsvDate(raw: String): Long? {
        val text = raw.trim()
        // ISO primeiro: o regex brasileiro casaria um pedaço de
        // "2027-01-02" como dia 27/mês 01/ano 2002.
        val isoFirst = Regex("""^(\d{4})-(\d{1,2})-(\d{1,2})""")
            .find(text)
        if (isoFirst != null) {
            val year = isoFirst.groupValues[1].toInt()
            val month = isoFirst.groupValues[2].toInt()
            val day = isoFirst.groupValues[3].toInt()
            if (month !in 1..12 || day !in 1..31) return null
            return Calendar.getInstance().apply {
                clear(); set(year, month - 1, day, 12, 0, 0)
            }.timeInMillis
        }
        val br = Regex("""(\d{1,2})[/-](\d{1,2})[/-](\d{2,4})""")
            .find(text)
        if (br != null) {
            val day = br.groupValues[1].toInt()
            val month = br.groupValues[2].toInt()
            var year = br.groupValues[3].toInt()
            if (year < 100) year += 2000
            if (month !in 1..12 || day !in 1..31) return null
            return Calendar.getInstance().apply {
                clear(); set(year, month - 1, day, 12, 0, 0)
            }.timeInMillis
        }
        val iso = Regex("""(\d{4})-(\d{1,2})-(\d{1,2})""").find(text)
        if (iso != null) {
            val year = iso.groupValues[1].toInt()
            val month = iso.groupValues[2].toInt()
            val day = iso.groupValues[3].toInt()
            if (month !in 1..12 || day !in 1..31) return null
            return Calendar.getInstance().apply {
                clear(); set(year, month - 1, day, 12, 0, 0)
            }.timeInMillis
        }
        return null
    }

    // --- Comum ---

    private fun imported(
        date: Long,
        signedAmount: Double,
        description: String,
        history: List<TransactionEntity>,
        externalId: String?
    ): Imported {
        val amount = abs(signedAmount)
        if (isInvoicePaymentText(description) && signedAmount < 0) {
            // Pagar a fatura não é gasto novo: transferência.
            return Imported(
                date, Ledger.TYPE_TRANSFER, amount, description,
                Ledger.INVOICE_PAYMENT_CATEGORY, externalId
            )
        }
        val type = if (signedAmount >= 0) "INCOME" else "EXPENSE"
        val category = Automation.suggestCategory(description, type, history)
            ?.category
            ?: if (type == "INCOME") "Receita" else "Outros"
        return Imported(date, type, amount, description, category, externalId)
    }

    fun isInvoicePaymentText(description: String): Boolean {
        val text = FinanceInsights.normalizeText(description)
        return ("fatura" in text && ("pagamento" in text || "pgto" in text ||
            "pagto" in text || "debito" in text || "quitacao" in text ||
            "pag " in text)) ||
            "pagamento cartao" in text || "pgto cartao" in text ||
            "pag cartao" in text || "quitacao fatura" in text
    }

    /** OFX usa ponto decimal: "1.234" é 1,234, não milhar. */
    fun parseOfxAmount(raw: String): Double? {
        val text = raw.trim().replace(",", ".")
        return text.toDoubleOrNull()?.takeIf { it.isFinite() }
            ?: parseAmount(raw)
    }

    /** Aceita -1.234,56 / -1234.56 / R$ 1.234,56 / (123,45). */
    fun parseAmount(raw: String): Double? {
        var text = raw.trim()
            .replace("R$", "", ignoreCase = true)
            .replace(" ", "")
        if (text.isEmpty()) return null
        var negative = false
        if (text.startsWith("(") && text.endsWith(")")) {
            negative = true
            text = text.substring(1, text.length - 1)
        }
        if (text.startsWith("-")) {
            negative = true
            text = text.substring(1)
        } else if (text.startsWith("+")) {
            text = text.substring(1)
        }
        val value = Money.parseBrl(text) ?: text.toDoubleOrNull()
            ?: return null
        return if (negative) -abs(value) else value
    }
}
