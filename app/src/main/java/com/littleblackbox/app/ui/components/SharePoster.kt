package com.littleblackbox.app.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.ui.graphics.asAndroidBitmap
import com.littleblackbox.app.data.LinkItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * 分享海报生成器：用 Android Canvas 绘制 1080×1440 的帖子卡片（标题 / 摘要 / 作者 / 二维码），
 * 二维码内容为帖子分享链接，输出 PNG 到应用缓存目录 share/ 下供 FileProvider 分享。
 */
object SharePoster {
    private const val WIDTH = 1080
    private const val HEIGHT = 1440

    suspend fun createPng(
        context: Context,
        link: LinkItem,
        shareUrl: String,
        summary: String,
        accentColor: Int,
    ): File? = withContext(Dispatchers.IO) {
        try {
            val bitmap = render(link, shareUrl, summary, accentColor)
            val dir = File(context.cacheDir, "share").apply { mkdirs() }
            val file = File(dir, "poster_${link.linkId}.png")
            FileOutputStream(file).use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out) }
            bitmap.recycle()
            file
        } catch (e: Exception) {
            null
        }
    }

    private fun render(link: LinkItem, shareUrl: String, summary: String, accentColor: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val bgColor = Color.parseColor("#F3F1ED")
        val ink = Color.parseColor("#161616")
        val sub = Color.parseColor("#6E6E6E")
        val hairline = Color.parseColor("#E9E6E0")
        canvas.drawColor(bgColor)

        // 白色圆角卡片
        val cardRect = RectF(52f, 52f, WIDTH - 52f, HEIGHT - 52f)
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        canvas.drawRoundRect(cardRect, 52f, 52f, cardPaint)

        val left = 128f
        val right = WIDTH - 128f
        val contentWidth = (right - left).toInt()
        var y = 136f

        // 品牌行：强调色圆点 + 文案
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor }
        canvas.drawCircle(left + 12f, y + 18f, 12f, dotPaint)
        val brandPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = sub
            textSize = 34f
            letterSpacing = 0.06f
        }
        canvas.drawText("玩聚 · 社区分享", left + 38f, y + 30f, brandPaint)
        y += 76f

        // 强调色短竖条
        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor }
        canvas.drawRoundRect(RectF(left, y, left + 92f, y + 12f), 6f, 6f, barPaint)
        y += 52f

        // 标题
        val title = link.title.trim().ifBlank { "来自玩聚的帖子分享" }
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            textSize = 64f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        y += drawWrapped(canvas, title, titlePaint, contentWidth, left, y, maxLines = 4)
        y += 34f

        // 摘要
        val body = summary.trim().ifBlank { "点击或扫码查看帖子详情与盒友评论。" }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = sub
            textSize = 40f
        }
        drawWrapped(canvas, body, bodyPaint, contentWidth, left, y, maxLines = 4)

        // 底部分隔区：作者信息 + 二维码
        val bottomTop = cardRect.bottom - 396f
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = hairline
            strokeWidth = 2f
        }
        canvas.drawLine(left, bottomTop, right, bottomTop, linePaint)

        val qrSize = 280f
        val qrLeft = right - qrSize
        val qrTop = bottomTop + 58f

        // 二维码白底描边框
        val qrFramePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        val qrStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = hairline
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        val qrFrame = RectF(qrLeft - 14f, qrTop - 14f, qrLeft + qrSize + 14f, qrTop + qrSize + 14f)
        canvas.drawRoundRect(qrFrame, 24f, 24f, qrFramePaint)
        canvas.drawRoundRect(qrFrame, 24f, 24f, qrStroke)
        val qrBitmap = generateQrBitmap(shareUrl, 560).asAndroidBitmap()
        val qrRect = RectF(qrLeft, qrTop, qrLeft + qrSize, qrTop + qrSize)
        val qrPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { isFilterBitmap = false }
        canvas.drawBitmap(qrBitmap, null, qrRect, qrPaint)

        // 作者头像占位（首字圆底） + 昵称 + 引导文案
        val author = link.user.displayName
        val avatarCx = left + 44f
        val avatarCy = qrTop + 64f
        val avatarBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = withAlpha(accentColor, 0.14f)
        }
        canvas.drawCircle(avatarCx, avatarCy, 44f, avatarBg)
        val avatarChar = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            textSize = 42f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(author.take(1), avatarCx, avatarCy + 15f, avatarChar)

        val namePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            textSize = 42f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val maxNameWidth = (qrLeft - 40f - (left + 108f)).coerceAtLeast(120f)
        val nameText = TextUtils.ellipsize(author, namePaint, maxNameWidth, TextUtils.TruncateAt.END).toString()
        canvas.drawText(nameText, left + 108f, avatarCy + 2f, namePaint)
        val hintPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = sub
            textSize = 30f
        }
        canvas.drawText("长按识别二维码，查看帖子和评论", left + 108f, avatarCy + 50f, hintPaint)

        return bitmap
    }

    private fun drawWrapped(
        canvas: Canvas,
        text: String,
        paint: TextPaint,
        width: Int,
        x: Float,
        y: Float,
        maxLines: Int,
    ): Int {
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setMaxLines(maxLines)
            .setEllipsize(TextUtils.TruncateAt.END)
            .setLineSpacing(0f, 1.2f)
            .setIncludePad(false)
            .build()
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
        return layout.height
    }

    private fun withAlpha(color: Int, alpha: Float): Int {
        val a = (alpha.coerceIn(0f, 1f) * 255).toInt()
        return Color.argb(a, Color.red(color), Color.green(color), Color.blue(color))
    }
}
