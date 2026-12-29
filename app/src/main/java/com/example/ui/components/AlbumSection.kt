package com.example.ui.components

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.remote.AlbumInfo
import com.example.data.remote.AlbumPhoto
import com.example.data.remote.AlbumSummary
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun AlbumSection(
    album: AlbumInfo,
    playerNickname: String,
    showAlbumStats: Boolean,
    onShowToast: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var previewPhoto by remember { mutableStateOf<AlbumPhoto?>(null) }
    var savingKey by remember { mutableStateOf<String?>(null) }

    val totalPhotos = album.summary?.photos?.takeIf { it > 0 }
        ?: album.slotCount.takeIf { it > 0 }
        ?: album.photos.size

    val triggerSave: (AlbumPhoto) -> Unit = { photo ->
        val url = photo.url
        val key = photo.photoId ?: "slot_${photo.slot}"
        if (url.isNullOrBlank()) {
            onShowToast("URL foto tidak tersedia")
        } else if (savingKey == null) {
            savingKey = key
            scope.launch {
                val res = saveImageUrlToGallery(
                    context = context,
                    url = url,
                    filePrefix = "album_${playerNickname}_s${photo.slot}",
                )
                savingKey = null
                res.onSuccess { path ->
                    onShowToast("Foto disimpan ke $path")
                }.onFailure { err ->
                    onShowToast("Gagal menyimpan: ${err.message ?: "terjadi kesalahan"}")
                }
            }
        }
    }

    previewPhoto?.let { photo ->
        val url = photo.url
        if (!url.isNullOrBlank()) {
            val isPopular = album.mostPopularPhoto?.slot != null && album.mostPopularPhoto.slot == photo.slot
            val subtitle = buildString {
                append("Slot #${photo.slot}")
                photo.uploadTime?.takeIf { it.isNotBlank() }?.let { raw ->
                    append(" • ${raw.take(10)}")
                }
                photo.ageDays?.let { days ->
                    append(" ($days hari)")
                }
                if (isPopular) append(" • Terpopuler")
            }
            val statsLine = if (showAlbumStats) {
                buildString {
                    append("${formatCount(photo.views)} dilihat")
                    append(" • ${formatCount(photo.likes)} suka")
                    append(" • ${formatCount(photo.commentsCount)} komentar")
                    photo.engagementRate?.let { rate ->
                        append(" • ${String.format(Locale.US, "%.2f", rate)}% ER")
                    }
                }
            } else {
                null
            }
            SaveableImagePreviewDialog(
                imageUrl = url,
                title = "Album $playerNickname",
                subtitle = subtitle,
                statsLine = statsLine,
                filePrefix = "album_${playerNickname}_s${photo.slot}",
                shareText = "Foto Album $playerNickname (Slot #${photo.slot})\n$url",
                onDismiss = { previewPhoto = null },
                onShowToast = onShowToast,
            )
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("album_section"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Header row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f),
            ) {
                PixelIconBadge(
                    icon = Icons.Rounded.PhotoLibrary,
                    containerColor = cs.primaryContainer,
                    contentColor = cs.onPrimaryContainer,
                )
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = "Album Foto",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = cs.onSurface,
                        maxLines = 1,
                    )
                    album.summary?.updatedAt?.date?.takeIf { it.isNotBlank() }?.let { updated ->
                        Text(
                            text = "Update ${updated.take(10)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
            }

            Surface(
                shape = CircleShape,
                color = cs.secondaryContainer,
            ) {
                Text(
                    text = "$totalPhotos Foto",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = cs.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                )
            }
        }

        // Summary Bento Card
        album.summary?.let { summary ->
            AlbumSummaryGrid(
                summary = summary,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }

        // Photos list (vertical scroll) or fallback note
        val validPhotos = remember(album.photos) { album.photos.filter { !it.url.isNullOrBlank() } }
        if (validPhotos.isNotEmpty()) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("album_photos_column"),
            ) {
                validPhotos.forEach { photo ->
                    val key = photo.photoId ?: "slot_${photo.slot}"
                    AlbumPhotoCard(
                        photo = photo,
                        isMostPopular = album.mostPopularPhoto?.slot == photo.slot,
                        showStats = showAlbumStats,
                        isSaving = savingKey == key,
                        onPreviewClick = { previewPhoto = photo },
                        onSaveClick = { triggerSave(photo) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        } else {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = cs.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("album_empty_note"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PhotoLibrary,
                        contentDescription = null,
                        tint = cs.onSurfaceVariant,
                        modifier = Modifier.size(22.dp),
                    )
                    Text(
                        text = album.photosNote?.takeIf { it.isNotBlank() }
                            ?: "Foto album belum tersedia atau disembunyikan oleh pemain.",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun AlbumSummaryGrid(
    summary: AlbumSummary,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = cs.surfaceContainerLow,
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, cs.outlineVariant.copy(alpha = 0.35f), RoundedCornerShape(22.dp)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AlbumSummaryTile(Icons.Rounded.Visibility, formatCompactCount(summary.views), "Views", Modifier.weight(1f))
                AlbumSummaryTile(Icons.Rounded.ThumbUp, formatCompactCount(summary.likes), "Likes", Modifier.weight(1f))
                AlbumSummaryTile(Icons.Rounded.ChatBubbleOutline, formatCompactCount(summary.comments), "Komentar", Modifier.weight(1f))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AlbumSummaryTile(Icons.Rounded.CardGiftcard, formatCompactCount(summary.giftsReceived), "Hadiah", Modifier.weight(1f))
                AlbumSummaryTile(Icons.Rounded.LocalFireDepartment, formatCompactCount(summary.popularity.toInt()), "Popularitas", Modifier.weight(1f))
                AlbumSummaryTile(Icons.Rounded.AutoGraph, formatCompactCount(summary.engagement), "Engagement", Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun AlbumSummaryTile(
    icon: ImageVector,
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = cs.surfaceContainerHigh.copy(alpha = 0.85f),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = cs.primary,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                color = cs.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = cs.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun AlbumPhotoCard(
    photo: AlbumPhoto,
    isMostPopular: Boolean,
    showStats: Boolean,
    isSaving: Boolean,
    onPreviewClick: () -> Unit,
    onSaveClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val cardShape = RoundedCornerShape(22.dp)

    Surface(
        shape = cardShape,
        color = cs.surfaceContainerLow,
        tonalElevation = 1.dp,
        modifier = modifier
            .border(1.dp, cs.outlineVariant.copy(alpha = 0.35f), cardShape)
            .testTag("album_photo_card_${photo.slot}"),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.92f)
                    .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                    .background(cs.surfaceContainerHigh)
                    .clickable(onClick = onPreviewClick)
                    .testTag("album_photo_preview_${photo.slot}"),
            ) {
                AsyncImage(
                    model = photo.url,
                    contentDescription = "Foto album slot ${photo.slot}",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )

                // Top-left slot pill
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.62f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp),
                ) {
                    Text(
                        text = "Slot #${photo.slot}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    )
                }

                if (isMostPopular) {
                    Surface(
                        shape = CircleShape,
                        color = cs.primary,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Whatshot,
                                contentDescription = null,
                                tint = cs.onPrimary,
                                modifier = Modifier.size(12.dp),
                            )
                            Text(
                                text = "Populer",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = cs.onPrimary,
                            )
                        }
                    }
                }

                // Bottom upload date scrim
                val uploadDate = photo.uploadTime?.take(10)
                if (!uploadDate.isNullOrBlank() || photo.ageDays != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color.Black.copy(alpha = 0.72f),
                                    ),
                                ),
                            )
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        val dateLabel = buildString {
                            if (!uploadDate.isNullOrBlank()) append(uploadDate)
                            photo.ageDays?.let { d ->
                                if (isNotEmpty()) append(" • ")
                                append("$d hr")
                            }
                        }
                        Text(
                            text = dateLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White,
                            maxLines = 1,
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (showStats) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MiniPhotoStat(Icons.Rounded.Visibility, formatCompactCount(photo.views))
                        MiniPhotoStat(Icons.Rounded.FavoriteBorder, formatCompactCount(photo.likes))
                        MiniPhotoStat(Icons.Rounded.ChatBubbleOutline, formatCompactCount(photo.commentsCount))
                        photo.engagementRate?.let { rate ->
                            Surface(
                                shape = CircleShape,
                                color = cs.primaryContainer,
                            ) {
                                Text(
                                    text = "${String.format(Locale.US, "%.1f", rate)}%",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                    ),
                                    color = cs.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                }

                FilledTonalButton(
                    onClick = onSaveClick,
                    enabled = !isSaving,
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("album_save_photo_${photo.slot}"),
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Menyimpan...")
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = "Simpan foto album",
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Simpan Foto")
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniPhotoStat(
    icon: ImageVector,
    value: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(13.dp),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
    }
}

@Composable
fun SaveableImagePreviewDialog(
    imageUrl: String,
    title: String,
    subtitle: String? = null,
    statsLine: String? = null,
    filePrefix: String,
    shareText: String,
    onDismiss: () -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    var isSaving by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = cs.surfaceContainerHigh,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .testTag("image_preview_dialog"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = cs.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (!subtitle.isNullOrBlank()) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("image_preview_close"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Tutup pratinjau",
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(cs.surfaceContainerLowest),
                    contentAlignment = Alignment.Center,
                ) {
                    AsyncImage(
                        model = imageUrl,
                        contentDescription = title,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                if (!statsLine.isNullOrBlank()) {
                    Text(
                        text = statsLine,
                        style = MaterialTheme.typography.labelMedium,
                        color = cs.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = {
                            if (!isSaving) {
                                isSaving = true
                                scope.launch {
                                    val result = saveImageUrlToGallery(
                                        context = context,
                                        url = imageUrl,
                                        filePrefix = filePrefix,
                                    )
                                    isSaving = false
                                    result.onSuccess { path ->
                                        onShowToast("Gambar disimpan ke $path")
                                    }.onFailure { err ->
                                        onShowToast("Gagal menyimpan: ${err.message ?: "terjadi kesalahan"}")
                                    }
                                }
                            }
                        },
                        enabled = !isSaving,
                        shape = CircleShape,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("image_preview_save_button"),
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = cs.onPrimary,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Menyimpan...")
                        } else {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Simpan ke Galeri", maxLines = 1)
                        }
                    }

                    FilledTonalButton(
                        onClick = {
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                putExtra(Intent.EXTRA_TEXT, shareText)
                                type = "text/plain"
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Bagikan Gambar"))
                        },
                        shape = CircleShape,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("image_preview_share_button"),
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = "Bagikan tautan gambar", modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}
