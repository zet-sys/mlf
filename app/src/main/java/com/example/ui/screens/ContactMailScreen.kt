package com.example.ui.screens

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.remote.CONTACT_MESSAGE_MAX
import com.example.data.remote.CONTACT_MESSAGE_MIN
import com.example.data.remote.CONTACT_OWNER_EMAIL
import com.example.data.remote.CONTACT_SUBJECT_MAX
import com.example.data.remote.CONTACT_SUBJECT_MIN
import com.example.data.remote.ContactCategory
import com.example.ui.components.AppTopBar
import com.example.ui.components.PixelIconBadge
import com.example.ui.components.PixelSectionLabel
import com.example.ui.components.copyToClipboard

private const val GMAIL_PACKAGE = "com.google.android.gm"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactMailScreen(
    onBack: () -> Unit,
    onShowToast: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    var category by remember { mutableStateOf(ContactCategory.PERTANYAAN) }
    var senderName by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var formError by remember { mutableStateOf<String?>(null) }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            AppTopBar(
                title = stringResource(R.string.contact_mail_title),
                subtitle = stringResource(R.string.contact_mail_subtitle),
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("contact_mail_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                        )
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("contact_mail_content"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // Destination email card
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        PixelIconBadge(
                            icon = Icons.Rounded.Mail,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Email Tujuan",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = CONTACT_OWNER_EMAIL,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(
                            onClick = {
                                copyToClipboard(context, "contact_mail_owner", CONTACT_OWNER_EMAIL)
                                onShowToast("Disalin: $CONTACT_OWNER_EMAIL")
                            },
                            modifier = Modifier.testTag("contact_copy_email_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = stringResource(R.string.cd_copy),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // Compose card
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PixelSectionLabel(stringResource(R.string.contact_mail_compose_section))
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = "Kategori",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                ContactCategory.entries.forEach { entry ->
                                    val selected = category == entry
                                    FilterChip(
                                        selected = selected,
                                        onClick = {
                                            category = entry
                                            formError = null
                                        },
                                        label = { Text(entry.label) },
                                        shape = CircleShape,
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        ),
                                        modifier = Modifier.testTag("contact_cat_${entry.storedValue.lowercase()}"),
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = senderName,
                                onValueChange = {
                                    senderName = it.take(80)
                                    formError = null
                                },
                                label = { Text(stringResource(R.string.contact_mail_name_label)) },
                                placeholder = { Text(stringResource(R.string.contact_mail_name_hint)) },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Words,
                                    imeAction = ImeAction.Next,
                                ),
                                colors = OutlinedTextFieldDefaults.colors(
                                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("contact_name_input"),
                            )

                            OutlinedTextField(
                                value = subject,
                                onValueChange = {
                                    subject = it.take(CONTACT_SUBJECT_MAX)
                                    formError = null
                                },
                                label = { Text(stringResource(R.string.contact_mail_subject_label)) },
                                placeholder = { Text(stringResource(R.string.contact_mail_subject_hint)) },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                supportingText = {
                                    Text(
                                        text = "${subject.length}/$CONTACT_SUBJECT_MAX",
                                        modifier = Modifier.fillMaxWidth(),
                                        textAlign = TextAlign.End,
                                    )
                                },
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Sentences,
                                    imeAction = ImeAction.Next,
                                ),
                                colors = OutlinedTextFieldDefaults.colors(
                                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("contact_subject_input"),
                            )

                            OutlinedTextField(
                                value = message,
                                onValueChange = {
                                    message = it.take(CONTACT_MESSAGE_MAX)
                                    formError = null
                                },
                                label = { Text(stringResource(R.string.contact_mail_message_label)) },
                                placeholder = { Text(stringResource(R.string.contact_mail_message_hint)) },
                                minLines = 5,
                                maxLines = 10,
                                shape = RoundedCornerShape(16.dp),
                                supportingText = {
                                    Text(
                                        text = "${message.length}/$CONTACT_MESSAGE_MAX",
                                        modifier = Modifier.fillMaxWidth(),
                                        textAlign = TextAlign.End,
                                    )
                                },
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Sentences,
                                ),
                                colors = OutlinedTextFieldDefaults.colors(
                                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("contact_message_input"),
                            )

                            AnimatedVisibility(visible = !formError.isNullOrBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ErrorOutline,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onErrorContainer,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Text(
                                            text = formError.orEmpty(),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                        )
                                    }
                                }
                            }

                            Text(
                                text = stringResource(R.string.contact_mail_gmail_note),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )

                            Spacer(modifier = Modifier.height(2.dp))

                            Button(
                                onClick = {
                                    val trimmedSubject = subject.trim()
                                    val trimmedMessage = message.trim()
                                    val trimmedName = senderName.trim()

                                    when {
                                        trimmedSubject.length < CONTACT_SUBJECT_MIN -> {
                                            formError = "Subjek minimal $CONTACT_SUBJECT_MIN karakter."
                                        }
                                        trimmedMessage.length < CONTACT_MESSAGE_MIN -> {
                                            formError = "Isi pesan minimal $CONTACT_MESSAGE_MIN karakter."
                                        }
                                        else -> {
                                            formError = null
                                            val formattedSubject = "[MLFinder - ${category.label}] $trimmedSubject"
                                            val formattedBody = buildString {
                                                appendLine(trimmedMessage)
                                                appendLine()
                                                appendLine("---")
                                                appendLine("Kategori: ${category.label}")
                                                if (trimmedName.isNotEmpty()) {
                                                    appendLine("Pengirim: $trimmedName")
                                                }
                                                append("Dikirim melalui aplikasi MLFinder")
                                            }
                                            openGmailConfirm(
                                                context = context,
                                                subject = formattedSubject,
                                                body = formattedBody,
                                                onFeedback = onShowToast,
                                            )
                                        }
                                    }
                                },
                                shape = CircleShape,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("contact_send_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.contact_mail_send_button),
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun openGmailConfirm(
    context: Context,
    subject: String,
    body: String,
    onFeedback: (String) -> Unit,
) {
    val mailUri = Uri.parse("mailto:$CONTACT_OWNER_EMAIL")
    val gmailIntent = Intent(Intent.ACTION_SENDTO, mailUri).apply {
        putExtra(Intent.EXTRA_EMAIL, arrayOf(CONTACT_OWNER_EMAIL))
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, body)
        setPackage(GMAIL_PACKAGE)
    }
    try {
        context.startActivity(gmailIntent)
        onFeedback("Membuka Gmail untuk konfirmasi…")
        return
    } catch (_: ActivityNotFoundException) {
        // Fallback to any installed email client
    }

    val fallbackIntent = Intent(Intent.ACTION_SENDTO, mailUri).apply {
        putExtra(Intent.EXTRA_EMAIL, arrayOf(CONTACT_OWNER_EMAIL))
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, body)
    }
    try {
        context.startActivity(Intent.createChooser(fallbackIntent, "Konfirmasi kirim melalui Email"))
        onFeedback("Membuka aplikasi email untuk konfirmasi…")
    } catch (_: ActivityNotFoundException) {
        copyToClipboard(context, "contact_mail_owner", CONTACT_OWNER_EMAIL)
        onFeedback("Gmail tidak ditemukan. Email $CONTACT_OWNER_EMAIL telah disalin.")
    }
}
