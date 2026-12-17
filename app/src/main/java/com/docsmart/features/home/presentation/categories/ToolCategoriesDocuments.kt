package com.docsmart.features.home.presentation.categories

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.BrandingWatermark
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CallSplit
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MergeType
import androidx.compose.material.icons.rounded.Numbers
import androidx.compose.material.icons.rounded.Password
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material.icons.rounded.Reorder
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.Summarize
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.VisibilityOff
import com.docsmart.R
import com.docsmart.core.navegation.NavRoutes
import com.docsmart.core.ui.theme.ColorPowerPoint
import com.docsmart.core.ui.theme.DocuBlue
import com.docsmart.core.ui.theme.PremiumGold
import com.docsmart.core.ui.theme.SmartBlue
import com.docsmart.core.ui.theme.SuccessGreen

internal fun organizeCategory() =
    ToolCategory(
        ToolCategoryId.ORGANIZE,
        R.string.home_cat_organize,
        Icons.Rounded.MergeType,
        DocuBlue,
        listOf(
            pdf("MERGE", R.string.pdf_merge, Icons.Rounded.MergeType),
            pdf("SPLIT", R.string.pdf_split, Icons.Rounded.CallSplit),
            pdf("ROTATE", R.string.pdf_rotate, Icons.Rounded.RotateRight),
            pdf("REORDER_PAGES", R.string.pdf_reorder_pages, Icons.Rounded.Reorder),
            pdf("NUMBER_PAGES", R.string.pdf_number_pages, Icons.Rounded.Numbers),
        ),
    )

internal fun editCategory(webHostBundled: Boolean) =
    ToolCategory(
        ToolCategoryId.EDIT,
        R.string.home_cat_edit,
        Icons.Rounded.Draw,
        SmartBlue,
        listOf(
            pdf("EDIT_TEXT", R.string.pdf_edit_text, Icons.Rounded.Edit),
            pdf("SIGN", R.string.pdf_sign, Icons.Rounded.Draw),
            pdf("FILL_FORM", R.string.pdf_fill_form, Icons.Rounded.Checklist),
            pdf("WATERMARK", R.string.pdf_watermark, Icons.Rounded.BrandingWatermark),
            pdf("CROP", R.string.pdf_crop, Icons.Rounded.Crop),
            pdf("REDACT", R.string.pdf_redact, Icons.Rounded.VisibilityOff),
        ) +
            webOnly(webHostBundled) {
                listOf(
                    web("firmar-pdf", R.string.webtool_firmar_pdf, Icons.Rounded.VerifiedUser),
                    web("editar-pdf", R.string.webtool_editar_pdf, Icons.Rounded.Edit),
                )
            },
    )

internal fun documentsCategory(webHostBundled: Boolean) =
    ToolCategory(
        ToolCategoryId.DOCUMENTS,
        R.string.home_cat_documents,
        Icons.Rounded.Description,
        ColorPowerPoint,
        listOf(native("summarize", R.string.sum_title, Icons.Rounded.Summarize, NavRoutes.Summarize.route)) +
            webOnly(webHostBundled) {
                listOf(
                    web("cuenta-de-cobro", R.string.webtool_cuenta_de_cobro, Icons.Rounded.Receipt),
                    web("hoja-de-vida", R.string.webtool_hoja_de_vida, Icons.Rounded.Badge),
                )
            },
    )

internal fun securityCategory(webHostBundled: Boolean) =
    ToolCategory(
        ToolCategoryId.SECURITY,
        R.string.home_cat_security,
        Icons.Rounded.Lock,
        PremiumGold,
        listOf(
            native("pdf-password", R.string.security_pdf_password, Icons.Rounded.Lock, NavRoutes.PdfPassword.route),
            native("secure-folder", R.string.home_security, Icons.Rounded.VerifiedUser, NavRoutes.Security.route),
            native("hash", R.string.util_hash, Icons.Rounded.Fingerprint, NavRoutes.UtilityHash.route),
            native("password", R.string.util_password, Icons.Rounded.Password, NavRoutes.UtilityPassword.route),
        ) +
            webOnly(webHostBundled) {
                listOf(
                    web("reparar-pdf", R.string.webtool_reparar_pdf, Icons.Rounded.Build),
                    web("quitar-metadatos", R.string.webtool_quitar_metadatos, Icons.Rounded.DeleteSweep),
                )
            },
    )

internal fun optimizeCategory(webHostBundled: Boolean) =
    ToolCategory(
        ToolCategoryId.OPTIMIZE,
        R.string.home_cat_optimize,
        Icons.Rounded.Compress,
        SuccessGreen,
        listOf(
            pdf("COMPRESS", R.string.pdf_compress, Icons.Rounded.Compress),
            pdf("COMPARE", R.string.pdf_compare, Icons.Rounded.CompareArrows),
            pdf("EXTRACT_IMAGES", R.string.pdf_extract_images, Icons.Rounded.Image),
        ) +
            webOnly(webHostBundled) {
                listOf(web("pdf-a-pdfa", R.string.webtool_pdf_a_pdfa, Icons.Rounded.Archive))
            },
    )
