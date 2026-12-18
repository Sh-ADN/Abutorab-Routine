package com.abutorab.routine

import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.widget.Toast
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.abutorab.routine.data.RoutineEntry
import com.abutorab.routine.ui.SearchMode
import com.abutorab.routine.ui.theme.DarkAppColors
import com.abutorab.routine.ui.theme.LightAppColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

sealed interface ShareCellContent {
    data object Empty : ShareCellContent
    data object Break : ShareCellContent
    data class Teacher(val items: List<TeacherCellItem>) : ShareCellContent
    data class Class(val items: List<ClassCellItem>) : ShareCellContent
}

data class ShareColumnHeader(
    val periodNum: Int,
    val isBreak: Boolean,
    val title: String,
    val timeRange: String?
)

data class ShareRowModel(
    val dayNum: Int,
    val dayLabel: String,
    val cells: List<ShareCellContent>
)

data class ShareRoutineModel(
    val schoolName: String,
    val schoolLocation: String,
    val title: String,
    val dayHeader: String,
    val breakLabel: String,
    val columns: List<ShareColumnHeader>,
    val rows: List<ShareRowModel>,
    val footerText: String
)

fun buildShareModel(
    entries: List<RoutineEntry>,
    mode: SearchMode,
    query: String,
    language: Language,
    calendar: Calendar = SchoolClock.now()
): ShareRoutineModel {
    val strings = appStrings(language)
    val title = if (mode == SearchMode.BY_CLASS) {
        strings.classScheduleTitle(displayClass(query, language))
    } else {
        strings.teacherRoutineTitle(query)
    }

    val columns = periodsConfig.map { period ->
        if (period.num == -1) {
            ShareColumnHeader(
                periodNum = -1,
                isBreak = true,
                title = strings.tableBreakHeader,
                timeRange = null
            )
        } else {
            ShareColumnHeader(
                periodNum = period.num,
                isBreak = false,
                title = displayPeriodName(period.num, language),
                timeRange = displayPeriodTime(period.time, language)
            )
        }
    }

    val rows = daysConfig.map { (dayVal, _) ->
        val dayLabel = displayDay(dayVal, language)
        val cells = periodsConfig.map { period ->
            if (period.num == -1) {
                ShareCellContent.Break
            } else {
                when (val cell = getCellDisplay(entries, dayVal, period.num, mode, query, language)) {
                    CellDisplay.Empty -> ShareCellContent.Empty
                    is CellDisplay.TeacherEntries -> ShareCellContent.Teacher(cell.items)
                    is CellDisplay.ClassEntries -> ShareCellContent.Class(cell.items)
                }
            }
        }
        ShareRowModel(dayNum = dayVal, dayLabel = dayLabel, cells = cells)
    }

    val dateStr = "${formatTimelineDate(calendar, language)} ${formatNumber(calendar.get(Calendar.YEAR), language)}"
    return ShareRoutineModel(
        schoolName = strings.schoolName,
        schoolLocation = strings.schoolLocation,
        title = title,
        dayHeader = strings.tableDayHeader,
        breakLabel = strings.tableBreakHeader,
        columns = columns,
        rows = rows,
        footerText = strings.shareFooter(dateStr)
    )
}

internal fun sanitizeShareName(name: String): String {
    val cleaned = name.trim()
        .replace(Regex("""[^A-Za-z0-9._-]+"""), "_")
        .replace(Regex("""_+"""), "_")
        .trim('_', '.')
    return cleaned.ifEmpty { "Routine" }
}

internal fun buildShareFileName(
    query: String,
    calendar: Calendar = SchoolClock.now()
): String {
    val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        timeZone = SchoolClock.DHAKA_TIME_ZONE
    }
    val datePart = formatter.format(calendar.time)
    return "Routine_${sanitizeShareName(query)}_$datePart.png"
}

private const val IMAGE_WIDTH = 2400
private const val MARGIN_X = 64
private const val DAY_COL_WIDTH = 240
private const val PERIOD_COL_WIDTH = 276
private const val BREAK_COL_WIDTH = 100
private const val GRID_WIDTH = 2272
private const val FRAME_RADIUS = 12f
private const val MIN_ROW_HEIGHT = 150
private const val MIN_HEADER_ROW_HEIGHT = 136
private const val HEADER_BAND_HEIGHT = 240
private const val GOLD_LINE_HEIGHT = 6
private const val LOGO_SIZE_PX = 160

private data class MeasuredCell(
    val layouts: List<StaticLayout>,
    val totalHeight: Int
)

private fun buildStaticLayout(
    text: CharSequence,
    paint: TextPaint,
    width: Int,
    alignment: Layout.Alignment
): StaticLayout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width.coerceAtLeast(1))
    .setAlignment(alignment)
    .setIncludePad(false)
    .build()

suspend fun renderRoutineBitmap(
    context: Context,
    model: ShareRoutineModel
): Bitmap = withContext(Dispatchers.Default) {
    val regularFont = ResourcesCompat.getFont(context, R.font.anek_bangla_regular) ?: Typeface.DEFAULT
    val mediumFont = ResourcesCompat.getFont(context, R.font.anek_bangla_medium) ?: regularFont
    val semiBoldFont = ResourcesCompat.getFont(context, R.font.anek_bangla_semibold) ?: mediumFont
    val boldFont = ResourcesCompat.getFont(context, R.font.anek_bangla_bold) ?: semiBoldFont

    // Always LightAppColors regardless of active app theme
    val pageColor = LightAppColors.page.toArgb()
    val surfaceColor = LightAppColors.surface.toArgb()
    val dayColumnColor = LightAppColors.dayColumn.toArgb()
    val breakSurfaceColor = LightAppColors.breakSurface.toArgb()
    val tableHeaderColor = LightAppColors.tableHeader.toArgb()
    val primaryDeepColor = LightAppColors.primaryDeep.toArgb()
    val primaryColor = LightAppColors.primary.toArgb()
    val goldColor = LightAppColors.accent.toArgb()
    val textPrimaryColor = LightAppColors.textPrimary.toArgb()
    val textSecondaryColor = LightAppColors.textSecondary.toArgb()
    val borderColor = LightAppColors.border.toArgb()
    val locationLightBlueColor = DarkAppColors.primary.toArgb()

    val rawLogo = BitmapFactory.decodeResource(context.resources, R.drawable.school_logo_large)
    val scaledLogo = if (rawLogo != null && rawLogo.height > 0) {
        val targetWidth = ((rawLogo.width.toFloat() / rawLogo.height.toFloat()) * LOGO_SIZE_PX).toInt()
            .coerceAtLeast(1)
        Bitmap.createScaledBitmap(rawLogo, targetWidth, LOGO_SIZE_PX, true).also {
            if (it !== rawLogo) rawLogo.recycle()
        }
    } else {
        rawLogo
    }

    try {
        val schoolNamePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = semiBoldFont
            textSize = 64f
            color = Color.WHITE
        }
        val locationPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = mediumFont
            textSize = 36f
            color = locationLightBlueColor
        }
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = semiBoldFont
            textSize = 56f
            color = primaryColor
        }

        val headerTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = boldFont
            textSize = 32f
            color = Color.WHITE
        }
        val headerTimePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = regularFont
            textSize = 24f
            color = Color.argb(210, 255, 255, 255)
        }
        val breakHeaderPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = semiBoldFont
            textSize = 28f
            color = textPrimaryColor
        }
        val dayCellPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = semiBoldFont
            textSize = 36f
            color = textPrimaryColor
        }
        val teacherClassPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = semiBoldFont
            textSize = 40f
            color = textPrimaryColor
        }
        val teacherSubjectPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = regularFont
            textSize = 34f
            color = textPrimaryColor
        }
        val classSubjectPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = semiBoldFont
            textSize = 36f
            color = textPrimaryColor
        }
        val classTeacherPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = mediumFont
            textSize = 32f
            color = primaryColor
        }
        val emptyDashPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = mediumFont
            textSize = 34f
            color = Color.argb(150, Color.red(textSecondaryColor), Color.green(textSecondaryColor), Color.blue(textSecondaryColor))
        }
        val breakVerticalPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = semiBoldFont
            textSize = 38f
            color = textSecondaryColor
        }
        val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = mediumFont
            textSize = 28f
            color = textSecondaryColor
        }

        val logoWidth = scaledLogo?.width ?: 0
        val headerTextLeft = MARGIN_X + if (logoWidth > 0) logoWidth + 32 else 0
        val headerTextWidth = (IMAGE_WIDTH - MARGIN_X - headerTextLeft).coerceAtLeast(100)
        val schoolNameLayout = buildStaticLayout(model.schoolName, schoolNamePaint, headerTextWidth, Layout.Alignment.ALIGN_NORMAL)
        val locationLayout = buildStaticLayout(model.schoolLocation, locationPaint, headerTextWidth, Layout.Alignment.ALIGN_NORMAL)
        val headerTextBlockHeight = schoolNameLayout.height + 8 + locationLayout.height
        val actualHeaderBandHeight = maxOf(HEADER_BAND_HEIGHT, headerTextBlockHeight + 64)

        val titleLayout = buildStaticLayout(model.title, titlePaint, GRID_WIDTH, Layout.Alignment.ALIGN_NORMAL)

        val colWidths = model.columns.map { if (it.isBreak) BREAK_COL_WIDTH else PERIOD_COL_WIDTH }
        val colOffsets = IntArray(colWidths.size)
        var cursorX = MARGIN_X + DAY_COL_WIDTH
        for (i in colWidths.indices) {
            colOffsets[i] = cursorX
            cursorX += colWidths[i]
        }

        // Measure header row
        val dayHeaderLayout = buildStaticLayout(model.dayHeader, headerTitlePaint, DAY_COL_WIDTH - 24, Layout.Alignment.ALIGN_CENTER)
        val headerLayouts = model.columns.mapIndexed { idx, col ->
            val colW = colWidths[idx]
            val innerW = (colW - 16).coerceAtLeast(24)
            if (col.isBreak) {
                val breakHead = buildStaticLayout(col.title, breakHeaderPaint, innerW, Layout.Alignment.ALIGN_CENTER)
                MeasuredCell(listOf(breakHead), breakHead.height)
            } else {
                val tLayout = buildStaticLayout(col.title, headerTitlePaint, innerW, Layout.Alignment.ALIGN_CENTER)
                val timeLayout = col.timeRange?.let {
                    buildStaticLayout(it, headerTimePaint, innerW, Layout.Alignment.ALIGN_CENTER)
                }
                val h = tLayout.height + if (timeLayout != null) 8 + timeLayout.height else 0
                MeasuredCell(listOfNotNull(tLayout, timeLayout), h)
            }
        }
        val headerRowHeight = maxOf(
            MIN_HEADER_ROW_HEIGHT,
            dayHeaderLayout.height + 36,
            (headerLayouts.maxOfOrNull { it.totalHeight } ?: 0) + 36
        )

        // Measure day rows
        val measuredRows = model.rows.map { row ->
            val dayLayout = buildStaticLayout(row.dayLabel, dayCellPaint, DAY_COL_WIDTH - 24, Layout.Alignment.ALIGN_CENTER)
            var maxCellHeight = dayLayout.height
            val measuredCells = row.cells.mapIndexed { colIdx, cell ->
                val innerW = (colWidths[colIdx] - 24).coerceAtLeast(24)
                when (cell) {
                    ShareCellContent.Break -> MeasuredCell(emptyList(), 0)
                    ShareCellContent.Empty -> {
                        val dashLayout = buildStaticLayout("-", emptyDashPaint, innerW, Layout.Alignment.ALIGN_CENTER)
                        maxCellHeight = maxOf(maxCellHeight, dashLayout.height)
                        MeasuredCell(listOf(dashLayout), dashLayout.height)
                    }
                    is ShareCellContent.Teacher -> {
                        val layouts = mutableListOf<StaticLayout>()
                        var totalH = 0
                        cell.items.forEachIndexed { idx, item ->
                            if (idx > 0) totalH += 14
                            val clsLayout = buildStaticLayout(item.className, teacherClassPaint, innerW, Layout.Alignment.ALIGN_CENTER)
                            val subLayout = buildStaticLayout(item.subject, teacherSubjectPaint, innerW, Layout.Alignment.ALIGN_CENTER)
                            layouts.add(clsLayout)
                            layouts.add(subLayout)
                            totalH += clsLayout.height + 4 + subLayout.height
                        }
                        maxCellHeight = maxOf(maxCellHeight, totalH)
                        MeasuredCell(layouts, totalH)
                    }
                    is ShareCellContent.Class -> {
                        val layouts = mutableListOf<StaticLayout>()
                        var totalH = 0
                        cell.items.forEachIndexed { idx, item ->
                            if (idx > 0) totalH += 14
                            val subLayout = buildStaticLayout(item.subject, classSubjectPaint, innerW, Layout.Alignment.ALIGN_CENTER)
                            val teachLayout = buildStaticLayout(item.teachers, classTeacherPaint, innerW, Layout.Alignment.ALIGN_CENTER)
                            layouts.add(subLayout)
                            layouts.add(teachLayout)
                            totalH += subLayout.height + 4 + teachLayout.height
                        }
                        maxCellHeight = maxOf(maxCellHeight, totalH)
                        MeasuredCell(layouts, totalH)
                    }
                }
            }
            val rowHeight = maxOf(MIN_ROW_HEIGHT, maxCellHeight + 40)
            Triple(dayLayout, measuredCells, rowHeight)
        }

        val footerLayout = buildStaticLayout(model.footerText, footerPaint, GRID_WIDTH, Layout.Alignment.ALIGN_NORMAL)

        val titleTop = actualHeaderBandHeight + GOLD_LINE_HEIGHT + 44
        val gridTop = titleTop + titleLayout.height + 32
        val rowsTop = gridTop + headerRowHeight
        val rowsTotalHeight = measuredRows.sumOf { it.third }
        val gridBottom = rowsTop + rowsTotalHeight
        val footerTop = gridBottom + 36
        val totalHeight = footerTop + footerLayout.height + 48

        val bitmap = Bitmap.createBitmap(IMAGE_WIDTH, totalHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Page background
        canvas.drawColor(pageColor)

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = borderColor
            strokeWidth = 2f
        }

        // Header band
        fillPaint.color = primaryDeepColor
        canvas.drawRect(0f, 0f, IMAGE_WIDTH.toFloat(), actualHeaderBandHeight.toFloat(), fillPaint)

        fillPaint.color = goldColor
        canvas.drawRect(
            0f,
            actualHeaderBandHeight.toFloat(),
            IMAGE_WIDTH.toFloat(),
            (actualHeaderBandHeight + GOLD_LINE_HEIGHT).toFloat(),
            fillPaint
        )

        if (scaledLogo != null) {
            val logoTop = (actualHeaderBandHeight - scaledLogo.height) / 2f
            canvas.drawBitmap(scaledLogo, MARGIN_X.toFloat(), logoTop, null)
        }

        val headerTextTop = (actualHeaderBandHeight - headerTextBlockHeight) / 2f
        canvas.save()
        canvas.translate(headerTextLeft.toFloat(), headerTextTop)
        schoolNameLayout.draw(canvas)
        canvas.translate(0f, (schoolNameLayout.height + 8).toFloat())
        locationLayout.draw(canvas)
        canvas.restore()

        // Title
        canvas.save()
        canvas.translate(MARGIN_X.toFloat(), titleTop.toFloat())
        titleLayout.draw(canvas)
        canvas.restore()

        // Grid rounded frame clip
        val gridLeft = MARGIN_X.toFloat()
        val gridRight = (MARGIN_X + GRID_WIDTH).toFloat()
        val gridRect = RectF(gridLeft, gridTop.toFloat(), gridRight, gridBottom.toFloat())
        val clipPath = Path().apply {
            addRoundRect(gridRect, FRAME_RADIUS, FRAME_RADIUS, Path.Direction.CW)
        }

        canvas.save()
        canvas.clipPath(clipPath)

        // Header row backgrounds & text
        fillPaint.color = tableHeaderColor
        canvas.drawRect(gridLeft, gridTop.toFloat(), (MARGIN_X + DAY_COL_WIDTH).toFloat(), rowsTop.toFloat(), fillPaint)
        drawCenteredLayout(canvas, dayHeaderLayout, gridLeft, gridTop.toFloat(), DAY_COL_WIDTH, headerRowHeight)

        var breakColLeft = 0f
        model.columns.forEachIndexed { idx, col ->
            val colLeft = colOffsets[idx].toFloat()
            val colW = colWidths[idx]
            if (col.isBreak) {
                breakColLeft = colLeft
                fillPaint.color = breakSurfaceColor
            } else {
                fillPaint.color = tableHeaderColor
            }
            canvas.drawRect(colLeft, gridTop.toFloat(), colLeft + colW, rowsTop.toFloat(), fillPaint)
            val measured = headerLayouts[idx]
            var yCursor = gridTop + (headerRowHeight - measured.totalHeight) / 2f
            measured.layouts.forEachIndexed { lIdx, layout ->
                if (lIdx > 0) yCursor += 8f
                canvas.save()
                canvas.translate(colLeft + (colW - layout.width) / 2f, yCursor)
                layout.draw(canvas)
                canvas.restore()
                yCursor += layout.height
            }
        }

        // Body rows
        var rowY = rowsTop.toFloat()
        measuredRows.forEach { (dayLayout, cells, rowH) ->
            // Day cell background & text
            fillPaint.color = dayColumnColor
            canvas.drawRect(gridLeft, rowY, gridLeft + DAY_COL_WIDTH, rowY + rowH, fillPaint)
            drawCenteredLayout(canvas, dayLayout, gridLeft, rowY, DAY_COL_WIDTH, rowH)

            // Period cells
            cells.forEachIndexed { colIdx, measured ->
                val col = model.columns[colIdx]
                if (!col.isBreak) {
                    val colLeft = colOffsets[colIdx].toFloat()
                    val colW = colWidths[colIdx]
                    fillPaint.color = surfaceColor
                    canvas.drawRect(colLeft, rowY, colLeft + colW, rowY + rowH, fillPaint)

                    var cellY = rowY + (rowH - measured.totalHeight) / 2f
                    val layouts = measured.layouts
                    val isPaired = layouts.size > 1
                    for (i in layouts.indices) {
                        val layout = layouts[i]
                        if (isPaired && i > 0) {
                            cellY += if (i % 2 == 1) 4f else 14f
                        }
                        canvas.save()
                        canvas.translate(colLeft + (colW - layout.width) / 2f, cellY)
                        layout.draw(canvas)
                        canvas.restore()
                        cellY += layout.height
                    }
                }
            }

            rowY += rowH
        }

        // Break column body span
        fillPaint.color = breakSurfaceColor
        canvas.drawRect(breakColLeft, rowsTop.toFloat(), breakColLeft + BREAK_COL_WIDTH, gridBottom.toFloat(), fillPaint)
        val breakCenterX = breakColLeft + BREAK_COL_WIDTH / 2f
        val breakCenterY = rowsTop + rowsTotalHeight / 2f
        val breakTextWidth = breakVerticalPaint.measureText(model.breakLabel)
        val fm = breakVerticalPaint.fontMetrics
        val breakBaselineOffset = -(fm.ascent + fm.descent) / 2f
        canvas.save()
        canvas.translate(breakCenterX, breakCenterY)
        canvas.rotate(-90f)
        canvas.drawText(model.breakLabel, -breakTextWidth / 2f, breakBaselineOffset, breakVerticalPaint)
        canvas.restore()

        // Interior grid lines
        // Header bottom divider across full width
        canvas.drawLine(gridLeft, rowsTop.toFloat(), gridRight, rowsTop.toFloat(), strokePaint)

        // Row dividers skipping Break column
        var divY = rowsTop.toFloat()
        for (i in 0 until measuredRows.lastIndex) {
            divY += measuredRows[i].third
            canvas.drawLine(gridLeft, divY, breakColLeft, divY, strokePaint)
            canvas.drawLine(breakColLeft + BREAK_COL_WIDTH, divY, gridRight, divY, strokePaint)
        }

        // Vertical column dividers
        for (x in colOffsets) {
            canvas.drawLine(x.toFloat(), gridTop.toFloat(), x.toFloat(), gridBottom.toFloat(), strokePaint)
        }

        canvas.restore()

        // Rounded outer border around grid frame
        strokePaint.strokeWidth = 2.5f
        canvas.drawRoundRect(gridRect, FRAME_RADIUS, FRAME_RADIUS, strokePaint)

        // Footer
        canvas.save()
        canvas.translate(MARGIN_X.toFloat(), footerTop.toFloat())
        footerLayout.draw(canvas)
        canvas.restore()

        bitmap
    } finally {
        scaledLogo?.recycle()
    }
}

private fun drawCenteredLayout(
    canvas: Canvas,
    layout: StaticLayout,
    cellLeft: Float,
    cellTop: Float,
    cellWidth: Int,
    cellHeight: Int
) {
    val x = cellLeft + (cellWidth - layout.width) / 2f
    val y = cellTop + (cellHeight - layout.height) / 2f
    canvas.save()
    canvas.translate(x, y)
    layout.draw(canvas)
    canvas.restore()
}

suspend fun shareRoutineImage(
    context: Context,
    entries: List<RoutineEntry>,
    mode: SearchMode,
    query: String,
    language: Language
) {
    val strings = appStrings(language)
    var bitmap: Bitmap? = null
    try {
        val model = buildShareModel(entries, mode, query, language)
        bitmap = renderRoutineBitmap(context, model)
        val fileName = buildShareFileName(query)

        val sharedFile = withContext(Dispatchers.IO) {
            val sharedDir = File(context.cacheDir, "shared")
            if (!sharedDir.exists()) {
                sharedDir.mkdirs()
            } else {
                sharedDir.listFiles()?.forEach { it.deleteRecursively() }
            }
            val outFile = File(sharedDir, fileName)
            FileOutputStream(outFile).use { output ->
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) {
                    "Failed to compress PNG"
                }
            }
            outFile
        }

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            sharedFile
        )
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri(null, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(sendIntent, strings.shareOption)
        context.startActivity(chooser)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        withContext(Dispatchers.Main) {
            Toast.makeText(context, strings.shareSaveFailedToast, Toast.LENGTH_SHORT).show()
        }
    } finally {
        bitmap?.recycle()
    }
}

suspend fun saveRoutineImageToGallery(
    context: Context,
    entries: List<RoutineEntry>,
    mode: SearchMode,
    query: String,
    language: Language
) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return

    val strings = appStrings(language)
    var bitmap: Bitmap? = null
    try {
        val model = buildShareModel(entries, mode, query, language)
        bitmap = renderRoutineBitmap(context, model)
        val fileName = buildShareFileName(query)

        withContext(Dispatchers.IO) {
            val resolver = context.contentResolver
            val contentValues = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Abutorab Routine")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
                ?: throw IllegalStateException("MediaStore insert returned null")
            try {
                resolver.openOutputStream(uri)?.use { output ->
                    check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) {
                        "Failed to compress PNG"
                    }
                } ?: throw IllegalStateException("MediaStore output stream was null")

                val doneValues = ContentValues().apply {
                    put(MediaStore.Images.Media.IS_PENDING, 0)
                }
                resolver.update(uri, doneValues, null, null)
            } catch (e: Exception) {
                resolver.delete(uri, null, null)
                throw e
            }
        }

        withContext(Dispatchers.Main) {
            Toast.makeText(context, strings.savedToGalleryToast, Toast.LENGTH_SHORT).show()
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        withContext(Dispatchers.Main) {
            Toast.makeText(context, strings.shareSaveFailedToast, Toast.LENGTH_SHORT).show()
        }
    } finally {
        bitmap?.recycle()
    }
}
