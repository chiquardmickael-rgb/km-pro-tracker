package fr.kmpro.tracker.report

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import fr.kmpro.tracker.data.FileStore
import fr.kmpro.tracker.data.OwnerType
import fr.kmpro.tracker.data.htCents
import fr.kmpro.tracker.data.km
import fr.kmpro.tracker.domain.Dates
import fr.kmpro.tracker.domain.IkMode
import fr.kmpro.tracker.domain.Money
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * Génère un rapport A4 sobre et imprimable avec PdfDocument (natif Android).
 * Mise en page en deux passes : les opérations de dessin sont enregistrées par page,
 * puis rejouées une fois le nombre total de pages connu (« page X/Y »).
 */
class PdfReport(private val data: ReportData, private val files: FileStore) {
    private val pageW = 595
    private val pageH = 842
    private val margin = 36f
    private val contentW = pageW - margin * 2
    private val bottomLimit = pageH - 50f

    private val pages = mutableListOf<MutableList<(Canvas) -> Unit>>()
    private var y = margin

    private val accent = Color.rgb(0, 110, 140)
    private val grey = Color.rgb(110, 110, 110)
    private val light = Color.rgb(236, 242, 246)

    private fun paint(size: Float, bold: Boolean = false, color: Int = Color.BLACK, align: Paint.Align = Paint.Align.LEFT) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size
        typeface = Typeface.create(Typeface.SANS_SERIF, if (bold) Typeface.BOLD else Typeface.NORMAL)
        this.color = color
        textAlign = align
    }

    private val pTitle = paint(16f, true, accent)
    private val pH2 = paint(11f, true, accent)
    private val pText = paint(8.5f)
    private val pBold = paint(8.5f, true)
    private val pSmall = paint(7.5f, color = grey)
    private val pCell = paint(7.5f)
    private val pCellBold = paint(7.5f, true)

    private fun newPage() { pages.add(mutableListOf()); y = margin }
    private fun op(block: (Canvas) -> Unit) { pages.last().add(block) }
    private fun ensure(h: Float) { if (y + h > bottomLimit) newPage() }

    private fun wrap(text: String, p: Paint, width: Float): List<String> {
        if (text.isEmpty()) return listOf("")
        val out = mutableListOf<String>()
        text.split('\n').forEach { para ->
            var rest = para
            if (rest.isEmpty()) out += ""
            while (rest.isNotEmpty()) {
                var n = p.breakText(rest, true, width, null)
                if (n <= 0) n = 1
                if (n < rest.length) {
                    val sp = rest.substring(0, n).lastIndexOf(' ')
                    if (sp > 0) n = sp + 1
                }
                out += rest.substring(0, n).trimEnd()
                rest = rest.substring(n).trimStart()
            }
        }
        return out
    }

    private fun text(s: String, p: Paint = pText, x: Float = margin, width: Float = contentW, lineGap: Float = 2f) {
        val lines = wrap(s, p, width)
        val lh = p.textSize + lineGap
        lines.forEach { line ->
            ensure(lh)
            val yy = y + p.textSize
            op { c -> c.drawText(line, x, yy, p) }
            y += lh
        }
    }

    private fun heading(s: String) {
        ensure(40f)
        y += 8f
        val yy = y + pH2.textSize
        op { c ->
            c.drawText(s.uppercase(), margin, yy, pH2)
            c.drawLine(margin, yy + 4f, margin + contentW, yy + 4f, Paint().apply { color = accent; strokeWidth = 1f })
        }
        y += pH2.textSize + 10f
    }

    data class Col(val title: String, val weight: Float, val align: Paint.Align = Paint.Align.LEFT)

    /** Tableau avec en-tête répété à chaque saut de page et cellules multi-lignes. */
    private fun table(cols: List<Col>, rows: List<List<String>>, boldRows: Set<Int> = emptySet(), shadeRows: Set<Int> = emptySet()) {
        val total = cols.sumOf { it.weight.toDouble() }.toFloat()
        val widths = cols.map { it.weight / total * contentW }
        val pad = 3f
        val lh = pCell.textSize + 2f
        fun header() {
            val h = lh + pad * 2
            ensure(h + lh * 2)
            val top = y
            op { c ->
                c.drawRect(RectF(margin, top, margin + contentW, top + h), Paint().apply { color = accent })
                var x = margin
                cols.forEachIndexed { i, col ->
                    val p = paint(7.5f, true, Color.WHITE, col.align)
                    val tx = when (col.align) { Paint.Align.RIGHT -> x + widths[i] - pad; Paint.Align.CENTER -> x + widths[i] / 2; else -> x + pad }
                    c.drawText(col.title, tx, top + pad + pCell.textSize, p)
                    x += widths[i]
                }
            }
            y += h
        }
        header()
        rows.forEachIndexed { r, row ->
            val bold = r in boldRows
            val cellPaint = if (bold) pCellBold else pCell
            val wrapped = row.mapIndexed { i, v -> wrap(v, cellPaint, widths[i] - pad * 2) }
            val h = wrapped.maxOf { it.size } * lh + pad * 2
            if (y + h > bottomLimit) { newPage(); header() }
            val top = y
            val shade = r in shadeRows || bold
            val zebra = r % 2 == 1
            op { c ->
                if (shade) c.drawRect(RectF(margin, top, margin + contentW, top + h), Paint().apply { color = Color.rgb(220, 232, 240) })
                else if (zebra) c.drawRect(RectF(margin, top, margin + contentW, top + h), Paint().apply { color = light })
                var x = margin
                wrapped.forEachIndexed { i, lines ->
                    val p = Paint(cellPaint).apply { textAlign = cols[i].align }
                    val tx = when (cols[i].align) { Paint.Align.RIGHT -> x + widths[i] - pad; Paint.Align.CENTER -> x + widths[i] / 2; else -> x + pad }
                    lines.forEachIndexed { li, line -> c.drawText(line, tx, top + pad + cellPaint.textSize + li * lh, p) }
                    x += widths[i]
                }
                c.drawLine(margin, top + h, margin + contentW, top + h, Paint().apply { color = Color.rgb(200, 200, 200); strokeWidth = 0.5f })
            }
            y += h
        }
        y += 6f
    }

    private fun keyValueBox(rows: List<Pair<String, String>>, highlight: Set<Int> = emptySet()) {
        val lh = 14f
        val h = rows.size * lh + 10f
        ensure(h)
        val top = y
        op { c ->
            c.drawRect(RectF(margin, top, margin + contentW, top + h), Paint().apply { color = light })
            c.drawRect(RectF(margin, top, margin + contentW, top + h), Paint().apply { color = accent; style = Paint.Style.STROKE; strokeWidth = 1f })
            rows.forEachIndexed { i, (k, v) ->
                val bold = i in highlight
                val yy = top + 5f + (i + 1) * lh - 3f
                c.drawText(k, margin + 8f, yy, if (bold) paint(9.5f, true, accent) else pText)
                c.drawText(v, margin + contentW - 8f, yy, if (bold) paint(9.5f, true, accent, Paint.Align.RIGHT) else paint(8.5f, align = Paint.Align.RIGHT))
            }
        }
        y += h + 8f
    }

    private fun loadBitmap(file: File, maxSide: Int): Bitmap? = runCatching {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, o)
        var s = 1
        while (o.outWidth / s > maxSide * 2 || o.outHeight / s > maxSide * 2) s *= 2
        BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = s })
    }.getOrNull()

    private fun renderPdfPages(file: File, maxPages: Int = 3): List<Bitmap> = runCatching {
        val out = mutableListOf<Bitmap>()
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { r ->
                for (i in 0 until minOf(r.pageCount, maxPages)) {
                    r.openPage(i).use { page ->
                        val scale = 1200f / maxOf(page.width, page.height)
                        val bmp = Bitmap.createBitmap((page.width * scale).toInt(), (page.height * scale).toInt(), Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                        out += bmp
                    }
                }
            }
        }
        out
    }.getOrDefault(emptyList())

    private fun image(bmp: Bitmap, caption: String, maxH: Float) {
        val ratio = bmp.height.toFloat() / bmp.width
        var w = contentW
        var h = w * ratio
        if (h > maxH) { h = maxH; w = h / ratio }
        ensure(h + 22f)
        val top = y
        val left = margin + (contentW - w) / 2
        op { c ->
            c.drawText(caption, margin, top + 9f, pBold)
            c.drawBitmap(bmp, null, RectF(left, top + 14f, left + w, top + 14f + h), Paint(Paint.FILTER_BITMAP_FLAG))
            c.drawRect(RectF(left, top + 14f, left + w, top + 14f + h), Paint().apply { color = grey; style = Paint.Style.STROKE; strokeWidth = 0.5f })
        }
        y += h + 24f
    }

    fun build(out: File) {
        val d = data
        val s = d.settings
        val t = d.totals
        newPage()

        // ---------- En-tête ----------
        val logo = s.logoPath.takeIf { it.isNotBlank() }?.let { loadBitmap(files.resolve(it), 300) }
        val headerTop = y
        op { c ->
            var x = margin
            if (logo != null) {
                val h = 46f
                val w = h * logo.width / logo.height
                c.drawBitmap(logo, null, RectF(margin, headerTop, margin + w, headerTop + h), Paint(Paint.FILTER_BITMAP_FLAG))
                x += w + 10f
            }
            c.drawText("Note de frais et indemnités kilométriques", x, headerTop + 18f, pTitle)
            c.drawText("Rapport n° ${d.number}", x, headerTop + 32f, pBold)
            c.drawText("Édité le ${LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy 'à' HH:mm"))}", x, headerTop + 44f, pSmall)
        }
        y += 56f
        val idLeft = listOf(
            "Salarié : " + s.fullName.ifBlank { "—" },
            "Matricule : " + s.employeeId.ifBlank { "—" },
            "Service : " + s.department.ifBlank { "—" },
        )
        val idRight = listOf(
            "Entreprise : " + s.company.ifBlank { "—" },
            "Adresse : " + s.address.replace('\n', ' ').ifBlank { "—" },
            "Période : " + (d.range?.label() ?: "toutes les dates"),
        )
        val boxTop = y
        val boxH = 50f
        op { c ->
            c.drawRect(RectF(margin, boxTop, margin + contentW, boxTop + boxH), Paint().apply { color = light })
            idLeft.forEachIndexed { i, l -> c.drawText(l, margin + 8f, boxTop + 14f + i * 13f, pText) }
            idRight.forEachIndexed { i, l ->
                val lines = wrap(l, pText, contentW / 2 - 12f)
                c.drawText(lines.first(), margin + contentW / 2, boxTop + 14f + i * 13f, pText)
            }
        }
        y += boxH + 4f
        if (d.filtersLabel.isNotBlank()) text("Filtres : ${d.filtersLabel}", pSmall)

        // ---------- Véhicules ----------
        val usedVehicles = d.trips.mapNotNull { it.vehicleId }.distinct().mapNotNull { d.vehicles[it] }
        if (usedVehicles.isNotEmpty()) {
            heading("Véhicule(s) utilisé(s)")
            val rows = usedVehicles.map { v ->
                val years = d.trips.filter { it.vehicleId == v.id }.map { LocalDate.ofEpochDay(it.date).year }.distinct().sorted()
                val scale = when (s.ikMode) {
                    IkMode.SCALE -> years.joinToString(" ; ") { y ->
                        val band = d.scales.map { it.toBand() }.firstOrNull { it.year == y && it.matches(v.type, v.fiscalHp) }
                        if (band == null) "Barème $y : non défini" else "Barème fiscal $y ${band.vehicleType.label} ${band.hpLabel()}" + (if (v.electricBonus) " (+20 % élec.)" else "")
                    }
                    IkMode.FIXED_RATE -> "Taux employeur ${Money.formatNumber(s.fixedRatePerKm, 3)} €/km"
                    IkMode.REAL_COSTS -> "Frais réels"
                }
                listOf("${v.name}\n${v.brand} ${v.model}".trim(), v.plate, "${v.fiscalHp} CV", v.energy.label, scale)
            }
            table(
                listOf(Col("Véhicule", 3f), Col("Immatriculation", 1.6f), Col("Puissance", 1f, Paint.Align.CENTER), Col("Énergie", 1.6f), Col("Barème utilisé", 3.5f)),
                rows,
            )
        }

        // ---------- Déplacements ----------
        heading("Déplacements (${d.trips.size})")
        if (d.trips.isEmpty()) text("Aucun déplacement sur la période.", pSmall) else {
            val rows = d.sortedTrips.map { tr ->
                val r = d.ik[tr.id]
                val refs = d.refsFor(OwnerType.TRIP, tr.id)
                listOf(
                    Dates.formatEpochDay(tr.date),
                    "${tr.startPlace.ifBlank { "?" }} → ${tr.endPlace.ifBlank { "?" }}" + (if (tr.waypoints.isNotBlank()) "\nvia ${tr.waypoints}" else ""),
                    (tr.clientId?.let { d.clients[it]?.name } ?: "") + (if (tr.contactPerson.isNotBlank()) "\n${tr.contactPerson}" else ""),
                    tr.purpose + (if (tr.project.isNotBlank()) "\nAff. ${tr.project}" else "") + (if (refs.isNotBlank()) "\n[$refs]" else ""),
                    Money.formatNumber(tr.km, 1),
                    if (tr.roundTrip) "Oui" else "",
                    r?.let { Money.formatNumber(it.effectiveRate, 3) } ?: "",
                    r?.let { Money.format(it.amount) } ?: "—",
                )
            }
            val totalRow = listOf("TOTAL", "", "", "", Money.formatNumber(t.km, 1), "", "", Money.format(t.ikTotal))
            table(
                listOf(
                    Col("Date", 1.3f), Col("Départ → Arrivée", 3.2f), Col("Client", 2f), Col("Motif", 2.6f),
                    Col("Km", 1f, Paint.Align.RIGHT), Col("A/R", 0.7f, Paint.Align.CENTER), Col("Taux €/km", 1.1f, Paint.Align.RIGHT), Col("Indemnité", 1.4f, Paint.Align.RIGHT),
                ),
                rows + listOf(totalRow), boldRows = setOf(rows.size),
            )
            if (s.ikMode == IkMode.SCALE) text(
                "Barème annuel exact : l'indemnité de chaque trajet est égale à f(cumul après) − f(cumul avant), f étant la formule de la tranche " +
                    "atteinte par le cumul annuel du véhicule. Le total de l'année correspond donc exactement au barème (régularisation intégrée).",
                pSmall,
            )
            if (s.commuteKm > 0 && d.trips.any { it.deductCommute }) text("Déduction du trajet domicile-travail habituel appliquée lorsque indiquée.", pSmall)
        }

        // ---------- Frais ----------
        heading("Frais (${d.expenses.size})")
        if (d.expenses.isEmpty()) text("Aucun frais sur la période.", pSmall) else {
            val rows = mutableListOf<List<String>>()
            val bold = mutableSetOf<Int>()
            val shade = mutableSetOf<Int>()
            d.sortedExpenses.groupBy { it.categoryId }.entries.sortedBy { en -> en.key?.let { d.categories[it]?.name } ?: "~" }.forEach { (cid, list) ->
                shade += rows.size
                rows += listOf((cid?.let { d.categories[it]?.name } ?: "Sans catégorie").uppercase(), "", "", "", "", "", "")
                list.forEach { e ->
                    val refs = d.refsFor(OwnerType.EXPENSE, e.id)
                    val extra = buildList {
                        e.covers?.let { add("$it couvert(s)") }
                        if (e.guests.isNotBlank()) add("Invités : ${e.guests}")
                        e.nights?.let { add("$it nuit(s)" + if (e.breakfastIncluded) ", petit-déj. inclus" else "") }
                        if (e.cityTaxCents > 0) add("Taxe séjour ${Money.formatCents(e.cityTaxCents)}")
                        if (refs.isNotBlank()) add("[$refs]")
                    }.joinToString("\n")
                    rows += listOf(
                        Dates.formatEpochDay(e.date),
                        (e.label.ifBlank { e.categoryId?.let { d.categories[it]?.name } ?: "" }) + (if (extra.isNotBlank()) "\n$extra" else ""),
                        e.supplier,
                        Money.formatCents(e.htCents),
                        Money.formatCents(e.vatCents) + (if (e.vatRate > 0) "\n(${Money.formatNumber(e.vatRate, 1)} %)" else ""),
                        Money.formatCents(e.amountCents),
                        e.payment.label,
                    )
                }
                bold += rows.size
                rows += listOf("Sous-total", "", "", Money.formatCents(list.sumOf { it.htCents }), Money.formatCents(list.sumOf { it.vatCents }), Money.formatCents(list.sumOf { it.amountCents }), "")
            }
            bold += rows.size
            rows += listOf("TOTAL FRAIS", "", "", Money.formatCents(t.htCents), Money.formatCents(t.vatCents), Money.formatCents(t.ttcCents), "")
            table(
                listOf(
                    Col("Date", 1.3f), Col("Nature", 3.4f), Col("Établissement", 2.2f), Col("HT", 1.2f, Paint.Align.RIGHT),
                    Col("TVA", 1.2f, Paint.Align.RIGHT), Col("TTC", 1.2f, Paint.Align.RIGHT), Col("Paiement", 1.8f),
                ),
                rows, boldRows = bold, shadeRows = shade,
            )
        }

        // ---------- Totaux ----------
        heading("Récapitulatif")
        keyValueBox(
            listOf(
                "Kilomètres indemnisables" to Money.formatKm(t.km),
                "Total indemnités kilométriques" to Money.format(t.ikTotal),
                "Total frais HT" to Money.formatCents(t.htCents),
                "Total TVA récupérable" to Money.formatCents(t.vatCents),
                "Total frais TTC" to Money.formatCents(t.ttcCents),
                "dont frais non remboursables (carte entreprise / espèces)" to Money.formatCents(t.nonReimbursableExpCents),
                "TOTAL À REMBOURSER (IK + frais payés personnellement)" to Money.format(t.toReimburse),
                "Montants déjà remboursés" to Money.format(t.alreadyReimbursed),
                "RESTE DÛ" to Money.format(t.remaining),
            ),
            highlight = setOf(6, 8),
        )

        // Sous-totaux par client
        val clientIds = (d.trips.map { it.clientId } + d.expenses.map { it.clientId }).distinct()
        if (clientIds.size > 1 || clientIds.firstOrNull() != null) {
            heading("Sous-totaux par client")
            val rows = clientIds.map { cid ->
                val tr = d.trips.filter { it.clientId == cid }
                val ex = d.expenses.filter { it.clientId == cid }
                val ikSum = tr.sumOf { d.ik[it.id]?.amount ?: 0.0 }
                val exSum = ex.sumOf { it.amountCents }
                listOf(
                    cid?.let { d.clients[it]?.name } ?: "Sans client",
                    Money.formatNumber(tr.sumOf { it.km }, 1),
                    Money.format(ikSum),
                    Money.formatCents(exSum),
                    Money.format(ikSum + Money.fromCents(ex.filter { it.payment.reimbursable }.sumOf { it.amountCents })),
                    if (tr.any { it.rebillable } || ex.any { it.rebillable }) "Oui" else "",
                )
            }.sortedBy { it[0] }
            table(
                listOf(Col("Client", 3f), Col("Km", 1f, Paint.Align.RIGHT), Col("IK", 1.3f, Paint.Align.RIGHT), Col("Frais TTC", 1.3f, Paint.Align.RIGHT), Col("À rembourser", 1.5f, Paint.Align.RIGHT), Col("Refact.", 1f, Paint.Align.CENTER)),
                rows,
            )
        }
        // Sous-totaux par catégorie de déplacement
        if (d.trips.isNotEmpty()) {
            heading("Sous-totaux par catégorie de déplacement")
            val rows = d.trips.groupBy { it.categoryId }.map { (cid, l) ->
                listOf(cid?.let { d.categories[it]?.name } ?: "Sans catégorie", "${l.size}", Money.formatNumber(l.sumOf { it.km }, 1), Money.format(l.sumOf { d.ik[it.id]?.amount ?: 0.0 }))
            }.sortedBy { it[0] }
            table(listOf(Col("Catégorie", 4f), Col("Nb", 0.8f, Paint.Align.RIGHT), Col("Km", 1.2f, Paint.Align.RIGHT), Col("IK", 1.5f, Paint.Align.RIGHT)), rows)
        }

        // ---------- Attestation et signatures ----------
        ensure(150f)
        heading("Attestation sur l'honneur")
        text(
            "Je soussigné(e) ${s.fullName.ifBlank { "………………………………" }} certifie sur l'honneur l'exactitude des informations figurant dans ce rapport, " +
                "que les déplacements déclarés ont été effectués à titre professionnel avec le(s) véhicule(s) indiqué(s), " +
                "et que les frais présentés n'ont pas fait l'objet d'un autre remboursement.",
        )
        y += 8f
        val sigTop = y
        val sigH = 80f
        ensure(sigH)
        op { c ->
            val w = contentW / 2 - 8f
            val box = Paint().apply { color = grey; style = Paint.Style.STROKE; strokeWidth = 0.8f }
            c.drawRect(RectF(margin, sigTop, margin + w, sigTop + sigH), box)
            c.drawRect(RectF(margin + w + 16f, sigTop, margin + 2 * w + 16f, sigTop + sigH), box)
            c.drawText("Le salarié — date et signature", margin + 6f, sigTop + 12f, pBold)
            c.drawText("Le responsable — date, visa et signature", margin + w + 22f, sigTop + 12f, pBold)
            c.drawText("Le ____ / ____ / ________", margin + 6f, sigTop + 28f, pSmall)
            c.drawText("Le ____ / ____ / ________", margin + w + 22f, sigTop + 28f, pSmall)
        }
        y += sigH + 6f

        // ---------- Annexe : justificatifs ----------
        val numbered = d.numberedAttachments
        if (numbered.isNotEmpty()) {
            newPage()
            heading("Annexe — justificatifs (${numbered.size})")
            numbered.forEach { (ref, a) ->
                val owner = if (a.ownerType == OwnerType.TRIP) d.trips.firstOrNull { it.id == a.ownerId }?.let { "Déplacement du ${Dates.formatEpochDay(it.date)} — ${it.startPlace} → ${it.endPlace}" }
                else d.expenses.firstOrNull { it.id == a.ownerId }?.let { "Frais du ${Dates.formatEpochDay(it.date)} — ${it.label.ifBlank { it.supplier }} — ${Money.formatCents(it.amountCents)}" }
                val caption = "$ref — ${owner ?: ""}${if (a.label.isNotBlank()) " (${a.label})" else ""}"
                val f = files.resolve(a.path)
                when {
                    !f.exists() -> text("$caption : fichier introuvable", pSmall)
                    a.mime.contains("pdf") -> {
                        val bmps = renderPdfPages(f)
                        if (bmps.isEmpty()) text("$caption : document PDF non lisible", pSmall)
                        bmps.forEachIndexed { i, b -> image(b, if (bmps.size > 1) "$caption — page ${i + 1}" else caption, 360f) }
                    }
                    else -> loadBitmap(f, 1400)?.let { image(it, caption, 340f) } ?: text("$caption : image non lisible", pSmall)
                }
            }
        }

        // ---------- Rendu final avec pagination ----------
        val doc = PdfDocument()
        val total = pages.size
        pages.forEachIndexed { i, ops ->
            val page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, i + 1).create())
            val c = page.canvas
            ops.forEach { it(c) }
            val fy = pageH - 24f
            c.drawLine(margin, fy - 10f, margin + contentW, fy - 10f, Paint().apply { color = Color.rgb(200, 200, 200); strokeWidth = 0.5f })
            c.drawText("Rapport n° ${d.number} — ${s.fullName}", margin, fy, pSmall)
            c.drawText("Page ${i + 1}/$total", margin + contentW, fy, paint(7.5f, color = grey, align = Paint.Align.RIGHT))
            doc.finishPage(page)
        }
        out.parentFile?.mkdirs()
        out.outputStream().use { doc.writeTo(it) }
        doc.close()
    }
}
