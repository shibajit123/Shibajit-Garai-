package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.AcademyConstants
import com.example.data.AcademyShowcasePost
import com.example.ui.theme.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class ShowcaseCategoryMeta(
    val key: String,
    val label: String,
    val shortLabel: String,
    val icon: ImageVector,
    val accent: Color,
    val bgTint: Color,
)

private val SHOWCASE_CATEGORIES = listOf(
    ShowcaseCategoryMeta("LAST_YEAR_RESULT", "Last Year Result", "Results", Icons.Default.EmojiEvents, GoldenAmberDeep, GoldenAmberSoft),
    ShowcaseCategoryMeta("FESTIVAL", "Festival", "Festivals", Icons.Default.Celebration, SunriseOrangeDark, SunriseOrangeLight),
    ShowcaseCategoryMeta("OCCASION", "Occasion", "Occasions", Icons.Default.AutoAwesome, VioletAccent, VioletAccent.copy(alpha = 0.14f)),
    ShowcaseCategoryMeta("ACHIEVEMENT", "Achievement", "Awards", Icons.Default.WorkspacePremium, EmeraldSuccess, EmeraldSuccess.copy(alpha = 0.14f)),
    ShowcaseCategoryMeta("CAMPUS_EVENT", "Campus Event", "Events", Icons.Default.PhotoLibrary, RoyalBlue, RoyalBlueContainer),
)

private fun categoryMetaFor(key: String): ShowcaseCategoryMeta {
    return SHOWCASE_CATEGORIES.firstOrNull { it.key == key } ?: SHOWCASE_CATEGORIES[2]
}

private fun formatShowcaseDate(post: AcademyShowcasePost): String {
    val ts = post.createdAt?.toDate() ?: return "Just now"
    return SimpleDateFormat("dd MMM yyyy", Locale.US).format(ts)
}

/**
 * Public Front-Page Gallery Section visible to ALL visitors (both unauthenticated guests and signed-in users).
 * Displays CEO-shared multi-photo posts: Last Year Results with student names, Festivals, Occasions & Achievements.
 */
@Composable
fun PublicAcademyShowcaseSection(
    posts: List<AcademyShowcasePost>,
    modifier: Modifier = Modifier,
) {
    var selectedCategory by remember { mutableStateOf("ALL") }
    var lightboxTarget by remember { mutableStateOf<Pair<AcademyShowcasePost, Int>?>(null) }

    val filteredPosts = remember(posts, selectedCategory) {
        if (selectedCategory == "ALL") posts else posts.filter { it.category == selectedCategory }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SectionHeading(
            eyebrow = "Live from CEO ${AcademyConstants.FOUNDER_NAME}",
            title = "Results, Festivals & Academy Moments",
        )

        // Category filter pills
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = selectedCategory == "ALL",
                onClick = { selectedCategory = "ALL" },
                label = { Text("All (${posts.size})") },
                leadingIcon = { Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier.testTag("showcase_filter_all"),
            )
            SHOWCASE_CATEGORIES.forEach { cat ->
                val count = posts.count { it.category == cat.key }
                FilterChip(
                    selected = selectedCategory == cat.key,
                    onClick = { selectedCategory = cat.key },
                    label = { Text(if (count > 0) "${cat.shortLabel} ($count)" else cat.shortLabel) },
                    leadingIcon = { Icon(cat.icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("showcase_filter_${cat.key.lowercase()}"),
                )
            }
        }

        if (filteredPosts.isEmpty()) {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("showcase_empty_card"),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(GoldenAmberSoft),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Default.Collections,
                            contentDescription = "Academy photo gallery",
                            tint = GoldenAmberDeep,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = if (posts.isEmpty()) "Official Academy Photo Gallery" else "No posts in this category yet",
                            style = MaterialTheme.typography.titleMedium,
                            color = RoyalBlueDeep,
                        )
                        Text(
                            text = if (posts.isEmpty()) {
                                "Last year board results with topper photos, festival celebrations, and campus occasions shared by CEO ${AcademyConstants.FOUNDER_NAME} appear live here for every visitor."
                            } else {
                                "Tap 'All' above to view all published results, festivals, and academy occasions."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary,
                        )
                    }
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                filteredPosts.forEach { post ->
                    PublicShowcasePostCard(
                        post = post,
                        onOpenPhoto = { photoIdx -> lightboxTarget = post to photoIdx },
                    )
                }
            }
        }
    }

    // Full-screen swipe/step lightbox when a visitor taps any photo
    val activeLightbox = lightboxTarget
    if (activeLightbox != null) {
        ShowcasePhotoLightboxDialog(
            post = activeLightbox.first,
            initialIndex = activeLightbox.second,
            onDismiss = { lightboxTarget = null },
        )
    }
}

@Composable
private fun PublicShowcasePostCard(
    post: AcademyShowcasePost,
    onOpenPhoto: (Int) -> Unit,
) {
    val meta = categoryMetaFor(post.category)
    val photos = post.imagesBase64

    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("showcase_post_card_${post.id}"),
    ) {
        // Metadata strip: Category + Pinned + Event/Year Label
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = meta.bgTint,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(meta.icon, contentDescription = null, tint = meta.accent, modifier = Modifier.size(14.dp))
                    Text(meta.label, style = MaterialTheme.typography.labelSmall, color = meta.accent, fontWeight = FontWeight.Bold)
                }
            }
            if (post.pinned) {
                StatusPill("PINNED", GoldenAmberSoft, GoldenAmberDeep)
            }
            if (!post.eventDateLabel.isNullOrBlank()) {
                StatusPill(post.eventDateLabel, RoyalBlueContainer, RoyalBlue)
            }
            if (photos.size > 1) {
                StatusPill("${photos.size} Photos", SunriseOrangeLight, SunriseOrangeDark)
            }
        }

        Spacer(Modifier.height(10.dp))

        // Multi-Photo Display (Full-width single photo OR swipeable multi-photo carousel)
        if (photos.size == 1) {
            ShowcasePhotoTile(
                base64 = photos[0],
                contentDescription = "${post.title} photo 1",
                badgeText = "Tap to zoom",
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp),
                onClick = { onOpenPhoto(0) },
                testTagName = "showcase_photo_${post.id}_0",
            )
        } else if (photos.size > 1) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                itemsIndexed(photos) { idx, imgBase64 ->
                    ShowcasePhotoTile(
                        base64 = imgBase64,
                        contentDescription = "${post.title} photo ${idx + 1} of ${photos.size}",
                        badgeText = "${idx + 1} / ${photos.size}",
                        modifier = Modifier
                            .width(256.dp)
                            .height(205.dp),
                        onClick = { onOpenPhoto(idx) },
                        testTagName = "showcase_photo_${post.id}_$idx",
                    )
                }
            }
        }

        // Student Topper / Result Highlight Ribbon (for Last Year Results & Achievements)
        if (!post.studentHighlightName.isNullOrBlank() || !post.resultHighlight.isNullOrBlank()) {
            Spacer(Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = GoldenAmberSoft,
                border = BorderStroke(1.dp, GoldenYellow),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Default.EmojiEvents,
                        contentDescription = "Student Result Highlight",
                        tint = GoldenAmberDeep,
                        modifier = Modifier.size(22.dp),
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        if (!post.studentHighlightName.isNullOrBlank()) {
                            Text(
                                text = post.studentHighlightName,
                                style = MaterialTheme.typography.titleSmall,
                                color = RoyalBlueDeep,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        if (!post.resultHighlight.isNullOrBlank()) {
                            Text(
                                text = post.resultHighlight,
                                style = MaterialTheme.typography.labelMedium,
                                color = SunriseOrangeDark,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Title & CEO Comment
        Text(
            text = post.title,
            style = MaterialTheme.typography.titleLarge,
            color = RoyalBlueDeep,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = post.comment,
            style = MaterialTheme.typography.bodyMedium,
            color = InkPrimary,
        )

        Spacer(Modifier.height(10.dp))
        HorizontalDivider(color = BorderSubtle)
        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Default.Verified, contentDescription = null, tint = RoyalBlue, modifier = Modifier.size(16.dp))
                Text(
                    text = post.publishedBy,
                    style = MaterialTheme.typography.labelSmall,
                    color = RoyalBlue,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Text(
                text = formatShowcaseDate(post),
                style = MaterialTheme.typography.labelSmall,
                color = InkSecondary,
            )
        }
    }
}

@Composable
private fun ShowcasePhotoTile(
    base64: String,
    contentDescription: String,
    badgeText: String,
    modifier: Modifier,
    onClick: () -> Unit,
    testTagName: String,
) {
    val bitmap = remember(base64) { decodeBase64ToImageBitmap(base64) }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(RoyalBlueContainer.copy(alpha = 0.4f))
            .clickable(onClick = onClick)
            .testTag(testTagName),
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.BrokenImage, contentDescription = "Photo unavailable", tint = InkSecondary)
            }
        }
        Surface(
            shape = RoundedCornerShape(50),
            color = InkPrimary.copy(alpha = 0.68f),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(8.dp),
        ) {
            Text(
                text = badgeText,
                style = MaterialTheme.typography.labelSmall,
                color = PureWhite,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }
    }
}

@Composable
private fun ShowcasePhotoLightboxDialog(
    post: AcademyShowcasePost,
    initialIndex: Int,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val photos = post.imagesBase64
    var currentIndex by remember(post.id, initialIndex) {
        mutableIntStateOf(initialIndex.coerceIn(0, (photos.size - 1).coerceAtLeast(0)))
    }
    var saveFeedback by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    val activeBase64 = photos.getOrNull(currentIndex)
    val bitmap = remember(activeBase64) { decodeBase64ToImageBitmap(activeBase64) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            shape = RoundedCornerShape(24.dp),
            color = RoyalBlueDeep,
            border = BorderStroke(1.5.dp, GoldenYellow.copy(alpha = 0.6f)),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Top Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = post.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = PureWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "Photo ${currentIndex + 1} of ${photos.size.coerceAtLeast(1)} • ${post.publishedBy}",
                            style = MaterialTheme.typography.labelSmall,
                            color = GoldenYellow,
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("showcase_lightbox_close"),
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Close photo viewer", tint = PureWhite)
                    }
                }

                // Image Canvas with Prev / Next controls
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color.Black.copy(alpha = 0.45f)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (bitmap != null) {
                        Image(
                            bitmap = bitmap,
                            contentDescription = "${post.title} full photo ${currentIndex + 1}",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    if (photos.size > 1) {
                        if (currentIndex > 0) {
                            IconButton(
                                onClick = {
                                    currentIndex -= 1
                                    saveFeedback = null
                                },
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .padding(6.dp)
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(InkPrimary.copy(alpha = 0.65f))
                                    .testTag("showcase_lightbox_prev"),
                            ) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous photo", tint = PureWhite)
                            }
                        }
                        if (currentIndex < photos.lastIndex) {
                            IconButton(
                                onClick = {
                                    currentIndex += 1
                                    saveFeedback = null
                                },
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .padding(6.dp)
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(InkPrimary.copy(alpha = 0.65f))
                                    .testTag("showcase_lightbox_next"),
                            ) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next photo", tint = PureWhite)
                            }
                        }
                    }
                }

                // Caption & Student Highlight
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 135.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (!post.studentHighlightName.isNullOrBlank() || !post.resultHighlight.isNullOrBlank()) {
                        Text(
                            text = listOfNotNull(
                                post.studentHighlightName?.takeIf { it.isNotBlank() },
                                post.resultHighlight?.takeIf { it.isNotBlank() },
                            ).joinToString(" • "),
                            style = MaterialTheme.typography.labelLarge,
                            color = GoldenYellow,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Text(
                        text = post.comment,
                        style = MaterialTheme.typography.bodySmall,
                        color = PureWhite.copy(alpha = 0.92f),
                    )
                }

                if (saveFeedback != null) {
                    Text(saveFeedback!!, style = MaterialTheme.typography.labelSmall, color = GoldenYellow)
                }

                // Bottom Action Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (activeBase64 != null) {
                        SunriseGradientButton(
                            text = if (isSaving) "Saving..." else "Save Photo",
                            icon = Icons.Default.Download,
                            enabled = !isSaving,
                            onClick = {
                                scope.launch {
                                    isSaving = true
                                    saveBase64ImageToGallery(context, activeBase64, "sunsshine_showcase")
                                        .onSuccess { msg -> saveFeedback = msg }
                                        .onFailure { err -> saveFeedback = err.localizedMessage ?: "Unable to save photo." }
                                    isSaving = false
                                }
                            },
                            modifier = Modifier.weight(1f),
                            testTagName = "showcase_lightbox_save",
                        )
                    }
                    OutlinedButton(
                        onClick = onDismiss,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = PureWhite),
                        border = BorderStroke(1.dp, PureWhite.copy(alpha = 0.6f)),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text("Close")
                    }
                }
            }
        }
    }
}

/**
 * CEO-Only Multi-Image Publisher & Manager Box inside the CEO Portal.
 * Uses Android's zero-permission PickMultipleVisualMedia(4) so CEO Shibajit Garai can attach
 * up to 4 photos per post (Last Year Results, Festivals, Occasions) and publish live to the Front Page.
 */
@Composable
fun CeoShowcasePublisherSection(
    posts: List<AcademyShowcasePost>,
    isBusy: Boolean,
    onPublishPost: (
        title: String,
        comment: String,
        category: String,
        studentHighlightName: String?,
        resultHighlight: String?,
        eventDateLabel: String?,
        imagesBase64: List<String>,
        pinned: Boolean,
        onSuccess: () -> Unit,
    ) -> Unit,
    onTogglePin: (postId: String, pinned: Boolean) -> Unit,
    onDeletePost: (postId: String, title: String) -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedCategory by remember { mutableStateOf("LAST_YEAR_RESULT") }
    var title by remember { mutableStateOf("") }
    var comment by remember { mutableStateOf("") }
    var studentHighlightName by remember { mutableStateOf("") }
    var resultHighlight by remember { mutableStateOf("") }
    var eventDateLabel by remember { mutableStateOf("") }
    var pinned by remember { mutableStateOf(false) }
    var stagedImages by remember { mutableStateOf<List<String>>(emptyList()) }
    var isCompressing by remember { mutableStateOf(false) }

    val multiPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 4),
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            isCompressing = true
            val remainingSlots = (4 - stagedImages.size).coerceAtLeast(0)
            if (remainingSlots == 0) {
                onShowMessage("Maximum 4 photos per post reached. Remove a photo to add another.")
                isCompressing = false
                return@launch
            }
            val newlyCompressed = mutableListOf<String>()
            for (uri in uris.take(remainingSlots)) {
                val b64 = compressImageUriToBase64(
                    context = context,
                    uri = uri,
                    maxDimensionPx = 800,
                    jpegQuality = 76,
                    maxBase64Chars = 150_000,
                )
                if (b64 != null) {
                    newlyCompressed.add(b64)
                }
            }
            if (newlyCompressed.isNotEmpty()) {
                stagedImages = (stagedImages + newlyCompressed).take(4)
                onShowMessage("Added ${newlyCompressed.size} photo(s) ready to publish (${stagedImages.size}/4).")
            } else {
                onShowMessage("Could not process selected photo(s). Please choose JPG or PNG images.")
            }
            isCompressing = false
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // CEO Composer Box
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("ceo_showcase_composer_card"),
        ) {
            SectionHeading(
                eyebrow = "Public Front Page Broadcast",
                title = "Share Results, Festivals & Photos",
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Everything published here appears live on the Sunsshine Academy Front Page for ALL visitors — including parents, prospective students, and guests.",
                style = MaterialTheme.typography.bodySmall,
                color = InkSecondary,
            )

            Spacer(Modifier.height(12.dp))
            Text("Post Category", style = MaterialTheme.typography.labelLarge, color = RoyalBlueDeep)
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SHOWCASE_CATEGORIES.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat.key,
                        onClick = { selectedCategory = cat.key },
                        label = { Text(cat.label) },
                        leadingIcon = { Icon(cat.icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.testTag("ceo_showcase_cat_${cat.key.lowercase()}"),
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = {
                    Text(
                        when (selectedCategory) {
                            "LAST_YEAR_RESULT" -> "Post Title (e.g., Board Toppers 2025)"
                            "FESTIVAL" -> "Festival Title (e.g., Saraswati Puja 2026)"
                            else -> "Post Title (e.g., Annual Prize Day)"
                        }
                    )
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ceo_showcase_title_input"),
            )

            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = comment,
                onValueChange = { comment = it },
                label = { Text("CEO Comment / Story / Caption") },
                placeholder = { Text("Write a proud message, result highlights, or festival wishes for all visitors...") },
                minLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ceo_showcase_comment_input"),
            )

            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = studentHighlightName,
                    onValueChange = { studentHighlightName = it },
                    label = { Text("Student Name (Optional)") },
                    placeholder = { Text("e.g., Aarav Banerjee") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ceo_showcase_student_name_input"),
                )
                OutlinedTextField(
                    value = resultHighlight,
                    onValueChange = { resultHighlight = it },
                    label = { Text("Score / Award (Optional)") },
                    placeholder = { Text("e.g., 97.4% CBSE") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ceo_showcase_result_input"),
                )
            }

            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = eventDateLabel,
                onValueChange = { eventDateLabel = it },
                label = { Text("Event / Year Tag (Optional)") },
                placeholder = { Text("e.g., Board Results 2025 • Saraswati Puja") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ceo_showcase_event_label_input"),
            )

            Spacer(Modifier.height(12.dp))

            // Multi-Photo Attachment Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Photos Attached (${stagedImages.size} / 4)",
                        style = MaterialTheme.typography.titleSmall,
                        color = RoyalBlueDeep,
                    )
                    Text(
                        "Select 1 to 4 photos at once from your gallery",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary,
                    )
                }
                FilledTonalButton(
                    onClick = {
                        multiPhotoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    enabled = !isCompressing && stagedImages.size < 4,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("ceo_showcase_pick_photos_btn"),
                ) {
                    if (isCompressing) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(6.dp))
                        Text("Processing...")
                    } else {
                        Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (stagedImages.isEmpty()) "Select Photos" else "Add More")
                    }
                }
            }

            if (stagedImages.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    itemsIndexed(stagedImages) { idx, b64 ->
                        val bmp = remember(b64) { decodeBase64ToImageBitmap(b64) }
                        Box(
                            modifier = Modifier
                                .size(104.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(RoyalBlueContainer),
                        ) {
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp,
                                    contentDescription = "Staged photo ${idx + 1}",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = InkPrimary.copy(alpha = 0.7f),
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(5.dp),
                            ) {
                                Text(
                                    "#${idx + 1}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PureWhite,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                            IconButton(
                                onClick = {
                                    stagedImages = stagedImages.filterIndexed { i, _ -> i != idx }
                                },
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(48.dp)
                                    .testTag("ceo_showcase_remove_staged_$idx"),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(CrimsonAlert),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Remove photo ${idx + 1}",
                                        tint = PureWhite,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Default.PushPin, contentDescription = null, tint = GoldenAmberDeep, modifier = Modifier.size(18.dp))
                    Text("Pin to top of Front Page", style = MaterialTheme.typography.bodyMedium, color = InkPrimary)
                }
                Switch(
                    checked = pinned,
                    onCheckedChange = { pinned = it },
                    modifier = Modifier.testTag("ceo_showcase_pin_switch"),
                )
            }

            Spacer(Modifier.height(12.dp))
            SunriseGradientButton(
                text = if (isBusy) "Publishing..." else "Publish to Academy Front Page",
                icon = Icons.Default.Publish,
                enabled = !isBusy && !isCompressing && title.trim().length >= 2 && comment.trim().length >= 2 && stagedImages.isNotEmpty(),
                onClick = {
                    onPublishPost(
                        title.trim(),
                        comment.trim(),
                        selectedCategory,
                        studentHighlightName.trim().takeIf { it.isNotEmpty() },
                        resultHighlight.trim().takeIf { it.isNotEmpty() },
                        eventDateLabel.trim().takeIf { it.isNotEmpty() },
                        stagedImages,
                        pinned,
                    ) {
                        title = ""
                        comment = ""
                        studentHighlightName = ""
                        resultHighlight = ""
                        eventDateLabel = ""
                        pinned = false
                        stagedImages = emptyList()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                testTagName = "ceo_showcase_publish_btn",
            )
        }

        // Live Published Posts Management List
        SectionHeading(
            eyebrow = "Live on Public Showcase",
            title = "Published Front Page Posts (${posts.size})",
        )

        if (posts.isEmpty()) {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    "No Front Page showcase posts published yet. Use the box above to share last year's board results, festival celebrations, or campus photos!",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary,
                )
            }
        } else {
            posts.forEach { post ->
                val meta = categoryMetaFor(post.category)
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ceo_showcase_manage_card_${post.id}"),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                StatusPill(meta.shortLabel, meta.bgTint, meta.accent)
                                if (post.pinned) StatusPill("PINNED", GoldenAmberSoft, GoldenAmberDeep)
                                StatusPill("${post.imagesBase64.size} photo(s)", RoyalBlueContainer, RoyalBlue)
                            }
                            Text(post.title, style = MaterialTheme.typography.titleMedium, color = RoyalBlueDeep)
                            if (!post.studentHighlightName.isNullOrBlank()) {
                                Text(
                                    "Student: ${post.studentHighlightName}" +
                                        if (!post.resultHighlight.isNullOrBlank()) " • ${post.resultHighlight}" else "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SunriseOrangeDark,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            Text(
                                post.comment,
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { onTogglePin(post.id, !post.pinned) },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("ceo_showcase_toggle_pin_${post.id}"),
                            ) {
                                Icon(
                                    Icons.Default.PushPin,
                                    contentDescription = if (post.pinned) "Unpin post" else "Pin post to top",
                                    tint = if (post.pinned) GoldenAmberDeep else InkSecondary,
                                )
                            }
                            IconButton(
                                onClick = { onDeletePost(post.id, post.title) },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("ceo_showcase_delete_${post.id}"),
                            ) {
                                Icon(
                                    Icons.Default.DeleteOutline,
                                    contentDescription = "Delete Front Page post ${post.title}",
                                    tint = CrimsonAlert,
                                )
                            }
                        }
                    }

                    if (post.imagesBase64.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            itemsIndexed(post.imagesBase64) { idx, b64 ->
                                val bmp = remember(b64) { decodeBase64ToImageBitmap(b64) }
                                Box(
                                    modifier = Modifier
                                        .size(68.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(RoyalBlueContainer),
                                ) {
                                    if (bmp != null) {
                                        Image(
                                            bitmap = bmp,
                                            contentDescription = "${post.title} thumbnail ${idx + 1}",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
