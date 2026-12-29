package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Diversity3
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.remote.AffinityInfo
import com.example.data.remote.AffinityPartner
import com.example.data.remote.AffinityShowcase

private const val DEFAULT_VISIBLE_PARTNERS = 6

private data class AffinityCategoryMeta(
    val key: String,
    val label: String,
    val order: Int,
)

private data class AffinityGroup(
    val meta: AffinityCategoryMeta,
    val partners: List<AffinityPartner>,
)

private fun classifyAffinityCategory(raw: String?): AffinityCategoryMeta {
    val lower = raw?.trim()?.lowercase().orEmpty()
    return when {
        lower.contains("pasangan") || lower.contains("partner") || lower.contains("lover") ->
            AffinityCategoryMeta(key = "pasangan", label = "Pasangan", order = 0)
        lower.contains("saudara") || lower.contains("bro") ->
            AffinityCategoryMeta(key = "saudara", label = "Saudara", order = 1)
        lower.contains("sahabat") || lower.contains("bestie") || lower.contains("friend") ->
            AffinityCategoryMeta(key = "sahabat", label = "Sahabat", order = 2)
        lower.contains("kepercayaan") || lower.contains("confidant") ->
            AffinityCategoryMeta(key = "kepercayaan", label = "Orang Kepercayaan", order = 3)
        else ->
            AffinityCategoryMeta(
                key = "lainnya",
                label = "Lainnya",
                order = 4,
            )
    }
}

private fun partnerDisplayName(partner: AffinityPartner): String =
    partner.nickname?.takeIf { it.isNotBlank() }
        ?: partner.display
            ?.replace(Regex("\\s*\\(\\d+\\)\\s*$"), "")
            ?.trim()
            ?.takeIf { it.isNotBlank() && !it.matches(Regex("^\\d+$")) }
        ?: "Tanpa Nama"

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AffinitySection(
    affinity: AffinityInfo,
    modifier: Modifier = Modifier,
) {
    val totalCount = affinity.total.takeIf { it > 0 } ?: affinity.partners.size
    val statusText = affinity.status?.takeIf { it.isNotBlank() }
        ?: if (affinity.isHidden) "Disembunyikan" else "Publik"
    val showcase = affinity.showcase?.takeIf {
        !it.relationship.isNullOrBlank() || !it.level.isNullOrBlank()
    }
    var expanded by remember(affinity.partners) { mutableStateOf(false) }

    // Sort partners by canonical category order then intimacy descending so they are never mixed randomly
    val sortedPartners = remember(affinity.partners) {
        affinity.partners.sortedWith(
            compareBy<AffinityPartner> { classifyAffinityCategory(it.relationship).order }
                .thenByDescending { it.intimacyScore }
                .thenBy { partnerDisplayName(it).lowercase() },
        )
    }

    val hasMore = sortedPartners.size > DEFAULT_VISIBLE_PARTNERS
    val visiblePartners = remember(sortedPartners, expanded) {
        if (expanded || !hasMore) sortedPartners else sortedPartners.take(DEFAULT_VISIBLE_PARTNERS)
    }

    val groupedPartners = remember(visiblePartners) {
        visiblePartners
            .groupBy { classifyAffinityCategory(it.relationship) }
            .entries
            .sortedBy { it.key.order }
            .map { (meta, list) -> AffinityGroup(meta = meta, partners = list) }
    }

    val totalPerCategory = remember(sortedPartners) {
        sortedPartners
            .groupingBy { classifyAffinityCategory(it.relationship).key }
            .eachCount()
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .testTag("profile_affinity_section"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Section Header with status & count pills
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            PixelSectionLabel(stringResource(R.string.section_affinity))
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (affinity.isHidden) {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = if (affinity.isHidden) {
                                Icons.Rounded.VisibilityOff
                            } else {
                                Icons.Rounded.Visibility
                            },
                            contentDescription = null,
                            tint = if (affinity.isHidden) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            },
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (affinity.isHidden) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            },
                            maxLines = 1,
                        )
                    }
                }
                if (totalCount > 0) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                    ) {
                        Text(
                            text = formatCount(totalCount),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        // Showcase Affinity Card
        if (showcase != null) {
            AffinityShowcaseCard(showcase = showcase)
        }

        // Grouped & Sorted Partners List (read-only, no avatar_url / images, no partner IDs)
        if (groupedPartners.isNotEmpty()) {
            // Compact category summary pills when there are multiple relationship groups
            if (groupedPartners.size > 1 || totalPerCategory.size > 1) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    totalPerCategory.entries
                        .sortedBy { entry ->
                            when (entry.key) {
                                "pasangan" -> 0
                                "saudara" -> 1
                                "sahabat" -> 2
                                "kepercayaan" -> 3
                                else -> 4
                            }
                        }
                        .take(4)
                        .forEach { (key, count) ->
                            val label = when (key) {
                                "pasangan" -> "Pasangan"
                                "saudara" -> "Saudara"
                                "sahabat" -> "Sahabat"
                                "kepercayaan" -> "Kepercayaan"
                                else -> "Lainnya"
                            }
                            val visual = relationshipVisual(label)
                            Surface(
                                shape = CircleShape,
                                color = visual.containerColor.copy(alpha = 0.7f),
                            ) {
                                Text(
                                    text = "$label $count",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = visual.contentColor,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                )
                            }
                        }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                groupedPartners.forEach { group ->
                    val visual = relationshipVisual(group.meta.label)
                    val fullCategoryCount = totalPerCategory[group.meta.key] ?: group.partners.size
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        // Clean category sub-header
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(visual.containerColor),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = visual.icon,
                                        contentDescription = null,
                                        tint = visual.contentColor,
                                        modifier = Modifier.size(13.dp),
                                    )
                                }
                                Text(
                                    text = group.meta.label,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                )
                            }
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            ) {
                                Text(
                                    text = "$fullCategoryCount",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    maxLines = 1,
                                )
                            }
                        }

                        // Grouped partner rows
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            group.partners.forEachIndexed { index, partner ->
                                AffinityPartnerRow(
                                    partner = partner,
                                    shape = pixelGroupItemShape(index, group.partners.size),
                                    visual = visual,
                                )
                            }
                        }
                    }
                }
            }
        } else if (showcase == null) {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    PixelIconBadge(
                        icon = Icons.Rounded.VisibilityOff,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = if (affinity.isHidden) {
                            "Daftar partner afinitas disembunyikan oleh pemain."
                        } else {
                            "Belum ada partner afinitas yang tercatat."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        if (hasMore) {
            val remaining = sortedPartners.size - DEFAULT_VISIBLE_PARTNERS
            FilledTonalButton(
                onClick = { expanded = !expanded },
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("affinity_expand_button"),
            ) {
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (expanded) {
                        "Tampilkan Lebih Sedikit"
                    } else {
                        "Lihat Semua Partner (+$remaining)"
                    },
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun AffinityShowcaseCard(showcase: AffinityShowcase) {
    val relation = showcase.relationship?.takeIf { it.isNotBlank() } ?: "Afinitas"
    val visual = relationshipVisual(relation)
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.tertiaryContainer,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("affinity_showcase_card"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            PixelIconBadge(
                icon = visual.icon,
                containerColor = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.14f),
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                size = 44.dp,
                iconSize = 22.dp,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Afinitas Utama",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.78f),
                )
                Text(
                    text = relation,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            val levelText = showcase.level?.takeIf { it.isNotBlank() }
                ?: if (showcase.rawLevel > 0) "Lv. ${showcase.rawLevel}" else null
            if (levelText != null) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.14f),
                ) {
                    Text(
                        text = levelText,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun AffinityPartnerRow(
    partner: AffinityPartner,
    shape: Shape,
    visual: RelationshipVisual,
) {
    val relation = partner.relationship?.takeIf { it.isNotBlank() } ?: "Partner"
    val displayName = partnerDisplayName(partner)

    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PixelIconBadge(
                icon = visual.icon,
                containerColor = visual.containerColor,
                contentColor = visual.contentColor,
                size = 38.dp,
                iconSize = 18.dp,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = displayName,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = relation,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (partner.intimacyScore > 0) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(12.dp),
                        )
                        Text(
                            text = formatCount(partner.intimacyScore),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

private data class RelationshipVisual(
    val icon: ImageVector,
    val containerColor: Color,
    val contentColor: Color,
)

@Composable
private fun relationshipVisual(relationship: String): RelationshipVisual {
    val lower = relationship.lowercase()
    return when {
        lower.contains("pasangan") || lower.contains("partner") || lower.contains("lover") -> RelationshipVisual(
            icon = Icons.Rounded.Favorite,
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
        )
        lower.contains("saudara") || lower.contains("bro") -> RelationshipVisual(
            icon = Icons.Rounded.Diversity3,
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        )
        lower.contains("sahabat") || lower.contains("bestie") || lower.contains("friend") -> RelationshipVisual(
            icon = Icons.Rounded.Group,
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        )
        lower.contains("kepercayaan") || lower.contains("confidant") -> RelationshipVisual(
            icon = Icons.Rounded.VerifiedUser,
            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        )
        else -> RelationshipVisual(
            icon = Icons.Rounded.Handshake,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
