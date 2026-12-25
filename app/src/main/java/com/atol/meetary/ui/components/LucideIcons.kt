package com.atol.meetary.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

// Crisp 24x24 Lucide-style stroke icons (round cap/join, 1.9dp stroke) with zero external dependency bloat.
object LucideIcons {

    private fun lucide(
        name: String,
        strokeWidth: Float = 1.9f,
        block: ImageVector.Builder.() -> Unit
    ): ImageVector = ImageVector.Builder(
        name = "Lucide.$name",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply(block).build()

    private fun ImageVector.Builder.strokePath(
        strokeWidth: Float = 1.9f,
        block: PathBuilder.() -> Unit
    ) {
        path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = strokeWidth,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = block
        )
    }

    // list-checks (Tasks)
    val ListChecks: ImageVector by lazy {
        lucide("ListChecks") {
            strokePath {
                moveTo(3f, 7f); lineTo(5f, 9f); lineTo(9f, 5f)
                moveTo(3f, 17f); lineTo(5f, 19f); lineTo(9f, 15f)
                moveTo(13f, 6f); lineTo(21f, 6f)
                moveTo(13f, 12f); lineTo(21f, 12f)
                moveTo(13f, 18f); lineTo(21f, 18f)
            }
        }
    }

    // sun (Light mode toggle)
    val Sun: ImageVector by lazy {
        lucide("Sun") {
            strokePath {
                moveTo(16f, 12f)
                arcTo(4f, 4f, 0f, true, true, 8f, 12f)
                arcTo(4f, 4f, 0f, true, true, 16f, 12f)
                moveTo(12f, 2f); lineTo(12f, 4f)
                moveTo(12f, 20f); lineTo(12f, 22f)
                moveTo(4.93f, 4.93f); lineTo(6.34f, 6.34f)
                moveTo(17.66f, 17.66f); lineTo(19.07f, 19.07f)
                moveTo(2f, 12f); lineTo(4f, 12f)
                moveTo(20f, 12f); lineTo(22f, 12f)
                moveTo(6.34f, 17.66f); lineTo(4.93f, 19.07f)
                moveTo(19.07f, 4.93f); lineTo(17.66f, 6.34f)
            }
        }
    }

    // moon (Dark mode toggle)
    val Moon: ImageVector by lazy {
        lucide("Moon") {
            strokePath {
                moveTo(12f, 3f)
                arcTo(6f, 6f, 0f, false, false, 21f, 12f)
                arcTo(9f, 9f, 0f, true, true, 12f, 3f)
                close()
            }
        }
    }

    // sliders-horizontal (Modern Settings / Preferences)
    val SlidersHorizontal: ImageVector by lazy {
        lucide("SlidersHorizontal") {
            strokePath {
                moveTo(21f, 4f); lineTo(14f, 4f)
                moveTo(10f, 4f); lineTo(3f, 4f)
                moveTo(21f, 12f); lineTo(12f, 12f)
                moveTo(8f, 12f); lineTo(3f, 12f)
                moveTo(21f, 20f); lineTo(16f, 20f)
                moveTo(12f, 20f); lineTo(3f, 20f)
                moveTo(14f, 2f); lineTo(14f, 6f)
                moveTo(8f, 10f); lineTo(8f, 14f)
                moveTo(16f, 18f); lineTo(16f, 22f)
            }
        }
    }

    // mic (Record / Meetings tab)
    val Mic: ImageVector by lazy {
        lucide("Mic") {
            strokePath {
                moveTo(12f, 2f)
                arcTo(3f, 3f, 0f, false, false, 9f, 5f)
                verticalLineTo(12f)
                arcTo(3f, 3f, 0f, false, false, 15f, 12f)
                verticalLineTo(5f)
                arcTo(3f, 3f, 0f, false, false, 12f, 2f)
                close()
                moveTo(19f, 10f)
                verticalLineTo(12f)
                arcTo(7f, 7f, 0f, false, true, 5f, 12f)
                verticalLineTo(10f)
                moveTo(12f, 19f); lineTo(12f, 22f)
                moveTo(8f, 22f); lineTo(16f, 22f)
            }
        }
    }

    // audio-lines (Waveform / Meeting item)
    val AudioLines: ImageVector by lazy {
        lucide("AudioLines") {
            strokePath {
                moveTo(2f, 10f); lineTo(2f, 13f)
                moveTo(6f, 6f); lineTo(6f, 17f)
                moveTo(10f, 3f); lineTo(10f, 21f)
                moveTo(14f, 8f); lineTo(14f, 15f)
                moveTo(18f, 5f); lineTo(18f, 18f)
                moveTo(22f, 10f); lineTo(22f, 13f)
            }
        }
    }

    // file-audio (Import Audio)
    val FileAudio: ImageVector by lazy {
        lucide("FileAudio") {
            strokePath {
                moveTo(17.5f, 22f); lineTo(18f, 22f)
                arcTo(2f, 2f, 0f, false, false, 20f, 20f)
                verticalLineTo(7f)
                lineTo(15f, 2f)
                horizontalLineTo(6f)
                arcTo(2f, 2f, 0f, false, false, 4f, 4f)
                verticalLineTo(7f)
                moveTo(14f, 2f); verticalLineTo(6f)
                arcTo(2f, 2f, 0f, false, false, 16f, 8f)
                horizontalLineTo(20f)
                moveTo(2f, 14f); verticalLineTo(18f)
                moveTo(6f, 11f); verticalLineTo(21f)
                moveTo(10f, 13f); verticalLineTo(19f)
                moveTo(14f, 15f); verticalLineTo(17f)
            }
        }
    }

    // network (Documents / Mind Map)
    val Network: ImageVector by lazy {
        lucide("Network") {
            strokePath {
                // Top center node (9,2)-(15,8)
                moveTo(10f, 2f); horizontalLineTo(14f)
                arcTo(1f, 1f, 0f, false, true, 15f, 3f)
                verticalLineTo(7f)
                arcTo(1f, 1f, 0f, false, true, 14f, 8f)
                horizontalLineTo(10f)
                arcTo(1f, 1f, 0f, false, true, 9f, 7f)
                verticalLineTo(3f)
                arcTo(1f, 1f, 0f, false, true, 10f, 2f)
                close()
                // Bottom-left node (2,16)-(8,22)
                moveTo(3f, 16f); horizontalLineTo(7f)
                arcTo(1f, 1f, 0f, false, true, 8f, 17f)
                verticalLineTo(21f)
                arcTo(1f, 1f, 0f, false, true, 7f, 22f)
                horizontalLineTo(3f)
                arcTo(1f, 1f, 0f, false, true, 2f, 21f)
                verticalLineTo(17f)
                arcTo(1f, 1f, 0f, false, true, 3f, 16f)
                close()
                // Bottom-right node (16,16)-(22,22)
                moveTo(17f, 16f); horizontalLineTo(21f)
                arcTo(1f, 1f, 0f, false, true, 22f, 17f)
                verticalLineTo(21f)
                arcTo(1f, 1f, 0f, false, true, 21f, 22f)
                horizontalLineTo(17f)
                arcTo(1f, 1f, 0f, false, true, 16f, 21f)
                verticalLineTo(17f)
                arcTo(1f, 1f, 0f, false, true, 17f, 16f)
                close()
                // Connectors
                moveTo(5f, 16f); verticalLineTo(13f)
                arcTo(1f, 1f, 0f, false, true, 6f, 12f)
                horizontalLineTo(18f)
                arcTo(1f, 1f, 0f, false, true, 19f, 13f)
                verticalLineTo(16f)
                moveTo(12f, 12f); verticalLineTo(8f)
            }
        }
    }

    // folder (Projects tab)
    val Folder: ImageVector by lazy {
        lucide("Folder") {
            strokePath {
                moveTo(20f, 20f)
                arcTo(2f, 2f, 0f, false, false, 22f, 18f)
                verticalLineTo(8f)
                arcTo(2f, 2f, 0f, false, false, 20f, 6f)
                horizontalLineTo(12.1f)
                arcTo(2f, 2f, 0f, false, true, 10.41f, 5.1f)
                lineTo(9.6f, 3.9f)
                arcTo(2f, 2f, 0f, false, false, 7.93f, 3f)
                horizontalLineTo(4f)
                arcTo(2f, 2f, 0f, false, false, 2f, 5f)
                verticalLineTo(18f)
                arcTo(2f, 2f, 0f, false, false, 4f, 20f)
                close()
            }
        }
    }

    // arrow-left (Back)
    val ArrowLeft: ImageVector by lazy {
        lucide("ArrowLeft") {
            strokePath {
                moveTo(12f, 19f); lineTo(5f, 12f); lineTo(12f, 5f)
                moveTo(19f, 12f); lineTo(5f, 12f)
            }
        }
    }

    // chevron-right
    val ChevronRight: ImageVector by lazy {
        lucide("ChevronRight") {
            strokePath {
                moveTo(9f, 18f); lineTo(15f, 12f); lineTo(9f, 6f)
            }
        }
    }

    // search
    val Search: ImageVector by lazy {
        lucide("Search") {
            strokePath {
                moveTo(19f, 11f)
                arcTo(8f, 8f, 0f, true, true, 3f, 11f)
                arcTo(8f, 8f, 0f, true, true, 19f, 11f)
                moveTo(21f, 21f); lineTo(16.65f, 16.65f)
            }
        }
    }

    // plus
    val Plus: ImageVector by lazy {
        lucide("Plus") {
            strokePath {
                moveTo(5f, 12f); lineTo(19f, 12f)
                moveTo(12f, 5f); lineTo(12f, 19f)
            }
        }
    }

    // upload
    val Upload: ImageVector by lazy {
        lucide("Upload") {
            strokePath {
                moveTo(21f, 15f); verticalLineTo(19f)
                arcTo(2f, 2f, 0f, false, true, 19f, 21f)
                horizontalLineTo(5f)
                arcTo(2f, 2f, 0f, false, true, 3f, 19f)
                verticalLineTo(15f)
                moveTo(17f, 8f); lineTo(12f, 3f); lineTo(7f, 8f)
                moveTo(12f, 3f); lineTo(12f, 15f)
            }
        }
    }

    // file-text (Document / PDF / Paste)
    val FileText: ImageVector by lazy {
        lucide("FileText") {
            strokePath {
                moveTo(15f, 2f); horizontalLineTo(6f)
                arcTo(2f, 2f, 0f, false, false, 4f, 4f)
                verticalLineTo(20f)
                arcTo(2f, 2f, 0f, false, false, 6f, 22f)
                horizontalLineTo(18f)
                arcTo(2f, 2f, 0f, false, false, 20f, 20f)
                verticalLineTo(7f)
                close()
                moveTo(14f, 2f); verticalLineTo(6f)
                arcTo(2f, 2f, 0f, false, false, 16f, 8f)
                horizontalLineTo(20f)
                moveTo(10f, 9f); horizontalLineTo(8f)
                moveTo(16f, 13f); horizontalLineTo(8f)
                moveTo(16f, 17f); horizontalLineTo(8f)
            }
        }
    }

    // copy
    val Copy: ImageVector by lazy {
        lucide("Copy") {
            strokePath {
                moveTo(10f, 8f); horizontalLineTo(20f)
                arcTo(2f, 2f, 0f, false, true, 22f, 10f)
                verticalLineTo(20f)
                arcTo(2f, 2f, 0f, false, true, 20f, 22f)
                horizontalLineTo(10f)
                arcTo(2f, 2f, 0f, false, true, 8f, 20f)
                verticalLineTo(10f)
                arcTo(2f, 2f, 0f, false, true, 10f, 8f)
                close()
                moveTo(4f, 16f)
                curveTo(2.9f, 16f, 2f, 15.1f, 2f, 14f)
                verticalLineTo(4f)
                curveTo(2f, 2.9f, 2.9f, 2f, 4f, 2f)
                horizontalLineTo(14f)
                curveTo(15.1f, 2f, 16f, 2.9f, 16f, 4f)
            }
        }
    }

    // share-2
    val Share2: ImageVector by lazy {
        lucide("Share2") {
            strokePath {
                moveTo(21f, 5f)
                arcTo(3f, 3f, 0f, true, true, 15f, 5f)
                arcTo(3f, 3f, 0f, true, true, 21f, 5f)
                moveTo(9f, 12f)
                arcTo(3f, 3f, 0f, true, true, 3f, 12f)
                arcTo(3f, 3f, 0f, true, true, 9f, 12f)
                moveTo(21f, 19f)
                arcTo(3f, 3f, 0f, true, true, 15f, 19f)
                arcTo(3f, 3f, 0f, true, true, 21f, 19f)
                moveTo(8.59f, 13.51f); lineTo(15.42f, 17.49f)
                moveTo(15.41f, 6.51f); lineTo(8.59f, 10.49f)
            }
        }
    }

    // more-vertical
    val MoreVertical: ImageVector by lazy {
        lucide("MoreVertical") {
            strokePath {
                moveTo(13f, 5f)
                arcTo(1f, 1f, 0f, true, true, 11f, 5f)
                arcTo(1f, 1f, 0f, true, true, 13f, 5f)
                moveTo(13f, 12f)
                arcTo(1f, 1f, 0f, true, true, 11f, 12f)
                arcTo(1f, 1f, 0f, true, true, 13f, 12f)
                moveTo(13f, 19f)
                arcTo(1f, 1f, 0f, true, true, 11f, 19f)
                arcTo(1f, 1f, 0f, true, true, 13f, 19f)
            }
        }
    }

    // pencil (Edit)
    val Pencil: ImageVector by lazy {
        lucide("Pencil") {
            strokePath {
                moveTo(17f, 3f)
                arcTo(2.85f, 2.83f, 0f, true, true, 21f, 7f)
                lineTo(7.5f, 20.5f)
                lineTo(2f, 22f)
                lineTo(3.5f, 16.5f)
                close()
                moveTo(15f, 5f); lineTo(19f, 9f)
            }
        }
    }

    // trash-2 (Delete)
    val Trash2: ImageVector by lazy {
        lucide("Trash2") {
            strokePath {
                moveTo(3f, 6f); lineTo(21f, 6f)
                moveTo(19f, 6f); verticalLineTo(20f)
                curveTo(19f, 21f, 18f, 22f, 17f, 22f)
                horizontalLineTo(7f)
                curveTo(6f, 22f, 5f, 21f, 5f, 20f)
                verticalLineTo(6f)
                moveTo(8f, 6f); verticalLineTo(4f)
                curveTo(8f, 3f, 9f, 2f, 10f, 2f)
                horizontalLineTo(14f)
                curveTo(15f, 2f, 16f, 3f, 16f, 4f)
                verticalLineTo(6f)
                moveTo(10f, 11f); verticalLineTo(17f)
                moveTo(14f, 11f); verticalLineTo(17f)
            }
        }
    }

    // check-circle-2 (Success / Empty tasks)
    val CheckCircle2: ImageVector by lazy {
        lucide("CheckCircle2") {
            strokePath {
                moveTo(22f, 12f)
                arcTo(10f, 10f, 0f, true, true, 2f, 12f)
                arcTo(10f, 10f, 0f, true, true, 22f, 12f)
                moveTo(9f, 12f); lineTo(11f, 14f); lineTo(15f, 10f)
            }
        }
    }

    // alert-circle (Error / Info)
    val AlertCircle: ImageVector by lazy {
        lucide("AlertCircle") {
            strokePath {
                moveTo(22f, 12f)
                arcTo(10f, 10f, 0f, true, true, 2f, 12f)
                arcTo(10f, 10f, 0f, true, true, 22f, 12f)
                moveTo(12f, 8f); lineTo(12f, 12f)
                moveTo(12f, 16f); lineTo(12.01f, 16f)
            }
        }
    }

    // info
    val Info: ImageVector by lazy {
        lucide("Info") {
            strokePath {
                moveTo(22f, 12f)
                arcTo(10f, 10f, 0f, true, true, 2f, 12f)
                arcTo(10f, 10f, 0f, true, true, 22f, 12f)
                moveTo(12f, 16f); lineTo(12f, 12f)
                moveTo(12f, 8f); lineTo(12.01f, 8f)
            }
        }
    }

    // file-down (Export / PDF)
    val FileDown: ImageVector by lazy {
        lucide("FileDown") {
            strokePath {
                moveTo(15f, 2f); horizontalLineTo(6f)
                arcTo(2f, 2f, 0f, false, false, 4f, 4f)
                verticalLineTo(20f)
                arcTo(2f, 2f, 0f, false, false, 6f, 22f)
                horizontalLineTo(18f)
                arcTo(2f, 2f, 0f, false, false, 20f, 20f)
                verticalLineTo(7f)
                close()
                moveTo(14f, 2f); verticalLineTo(6f)
                arcTo(2f, 2f, 0f, false, false, 16f, 8f)
                horizontalLineTo(20f)
                moveTo(12f, 18f); verticalLineTo(12f)
                moveTo(9f, 15f); lineTo(12f, 18f); lineTo(15f, 15f)
            }
        }
    }

    // map-pin (Meeting location)
    val MapPin: ImageVector by lazy {
        lucide("MapPin") {
            strokePath {
                moveTo(20f, 10f)
                curveTo(20f, 14.993f, 14.461f, 20.193f, 12.601f, 21.799f)
                arcTo(1f, 1f, 0f, false, true, 11.399f, 21.799f)
                curveTo(9.539f, 20.193f, 4f, 14.993f, 4f, 10f)
                arcTo(8f, 8f, 0f, false, true, 20f, 10f)
                close()
                moveTo(15f, 10f)
                arcTo(3f, 3f, 0f, true, true, 9f, 10f)
                arcTo(3f, 3f, 0f, true, true, 15f, 10f)
            }
        }
    }

    // camera (Take meeting photo)
    val Camera: ImageVector by lazy {
        lucide("Camera") {
            strokePath {
                moveTo(14.5f, 4f); horizontalLineTo(9.5f)
                lineTo(7f, 7f); horizontalLineTo(4f)
                arcTo(2f, 2f, 0f, false, false, 2f, 9f)
                verticalLineTo(18f)
                arcTo(2f, 2f, 0f, false, false, 4f, 20f)
                horizontalLineTo(20f)
                arcTo(2f, 2f, 0f, false, false, 22f, 18f)
                verticalLineTo(9f)
                arcTo(2f, 2f, 0f, false, false, 20f, 7f)
                horizontalLineTo(17f)
                close()
                moveTo(15f, 13f)
                arcTo(3f, 3f, 0f, true, true, 9f, 13f)
                arcTo(3f, 3f, 0f, true, true, 15f, 13f)
            }
        }
    }

    // image (Upload photo from gallery)
    val Image: ImageVector by lazy {
        lucide("Image") {
            strokePath {
                moveTo(5f, 3f); horizontalLineTo(19f)
                arcTo(2f, 2f, 0f, false, true, 21f, 5f)
                verticalLineTo(19f)
                arcTo(2f, 2f, 0f, false, true, 19f, 21f)
                horizontalLineTo(5f)
                arcTo(2f, 2f, 0f, false, true, 3f, 19f)
                verticalLineTo(5f)
                arcTo(2f, 2f, 0f, false, true, 5f, 3f)
                close()
                moveTo(11f, 9f)
                arcTo(2f, 2f, 0f, true, true, 7f, 9f)
                arcTo(2f, 2f, 0f, true, true, 11f, 9f)
                moveTo(21f, 15f)
                lineTo(17.914f, 11.914f)
                arcTo(2f, 2f, 0f, false, false, 15.086f, 11.914f)
                lineTo(6f, 21f)
            }
        }
    }

    // sparkles (AI Edit Assistant)
    val Sparkles: ImageVector by lazy {
        lucide("Sparkles") {
            strokePath {
                moveTo(12f, 3f)
                lineTo(13.8f, 8.2f)
                lineTo(19f, 10f)
                lineTo(13.8f, 11.8f)
                lineTo(12f, 17f)
                lineTo(10.2f, 11.8f)
                lineTo(5f, 10f)
                lineTo(10.2f, 8.2f)
                close()
                moveTo(19f, 3f); verticalLineTo(7f)
                moveTo(17f, 5f); horizontalLineTo(21f)
                moveTo(5f, 17f); verticalLineTo(21f)
                moveTo(3f, 19f); horizontalLineTo(7f)
            }
        }
    }

    // check-square (Select all)
    val CheckSquare: ImageVector by lazy {
        lucide("CheckSquare") {
            strokePath {
                moveTo(5f, 3f); horizontalLineTo(19f)
                arcTo(2f, 2f, 0f, false, true, 21f, 5f)
                verticalLineTo(19f)
                arcTo(2f, 2f, 0f, false, true, 19f, 21f)
                horizontalLineTo(5f)
                arcTo(2f, 2f, 0f, false, true, 3f, 19f)
                verticalLineTo(5f)
                arcTo(2f, 2f, 0f, false, true, 5f, 3f)
                close()
                moveTo(9f, 12f); lineTo(11f, 14f); lineTo(15f, 10f)
            }
        }
    }

    // external-link (Open source file)
    val ExternalLink: ImageVector by lazy {
        lucide("ExternalLink") {
            strokePath {
                moveTo(15f, 3f); horizontalLineTo(21f); verticalLineTo(9f)
                moveTo(10f, 14f); lineTo(21f, 3f)
                moveTo(18f, 13f); verticalLineTo(19f)
                arcTo(2f, 2f, 0f, false, true, 16f, 21f)
                horizontalLineTo(5f)
                arcTo(2f, 2f, 0f, false, true, 3f, 19f)
                verticalLineTo(8f)
                arcTo(2f, 2f, 0f, false, true, 5f, 6f)
                horizontalLineTo(11f)
            }
        }
    }

    // x (Close / Cancel selection)
    val X: ImageVector by lazy {
        lucide("X") {
            strokePath {
                moveTo(18f, 6f); lineTo(6f, 18f)
                moveTo(6f, 6f); lineTo(18f, 18f)
            }
        }
    }
}
