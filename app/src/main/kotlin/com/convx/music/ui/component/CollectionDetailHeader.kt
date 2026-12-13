package com.convx.music.ui.component

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.convx.music.LocalAmbientBackgroundColor
import com.convx.music.LocalPlayerConnection
import com.convx.music.R
import com.convx.music.ui.ios.compat.LocalContentColor
import com.convx.music.ui.ios.compat.Text
import com.convx.music.ui.player.StreamPlayerModel
import com.convx.music.ui.player.StreamSaveToggleButton
import com.convx.music.ui.screens.library.apple.SfStyle
import com.convx.music.ui.utils.SharedArtworkSeedImage
import com.convx.music.ui.utils.sharedArtworkTarget
import com.convx.music.ui.utils.sharedTitleTarget

private val DetailBaseDark = Color(StreamPlayerModel.BASE_DARK_ARGB)
private val DetailAccentGreen = Color(StreamPlayerModel.ACCENT_MINT_ARGB)
private val DetailSecondaryGray = Color(0xFFB3B3B3)

@Composable
fun CollectionDetailHeader(
    title: String,
    artwork: String?,
    metadata: String,
    foreground: Color,
    playing: Boolean,
    enabled: Boolean,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    description: String? = null,
    descriptionRuns: List<LinkSegment>? = null,
    rightSymbol: String = "ellipsis",
    onRightAction: (() -> Unit)? = null,
    onEditCover: (() -> Unit)? = null,
    onSearch: (() -> Unit)? = null,
    searchValue: TextFieldValue? = null,
    onSearchValueChange: ((TextFieldValue) -> Unit)? = null,
    onSearchImeAction: (() -> Unit)? = null,
    searchFocusRequester: FocusRequester? = null,
    titleContent: (@Composable () -> Unit)? = null,
    artworkOverlay: (@Composable BoxScope.() -> Unit)? = null,
    headerTint: Color = Color.Unspecified,
    isSaved: Boolean? = null,
    onToggleSave: (() -> Unit)? = null,
    onMoreAction: (() -> Unit)? = null,
) {
    val playerConnection = LocalPlayerConnection.current
    val shuffleEnabled = if (playerConnection != null) {
        val state by playerConnection.shuffleModeEnabled.collectAsStateWithLifecycle()
        state
    } else {
        false
    }

    val ambientColor = LocalAmbientBackgroundColor.current.value
    val seedColor = when {
        headerTint.isSpecified -> headerTint
        ambientColor.isSpecified -> ambientColor
        else -> Color(0xFF2B354F)
    }

    CompositionLocalProvider(LocalContentColor provides Color.White) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            seedColor,
                            seedColor.copy(alpha = 0.58f),
                            DetailBaseDark,
                        ),
                    ),
                )
                .then(modifier),
        ) {
            val artworkSize = minOf(maxWidth * 0.60f, 224.dp)
            var artworkFailed by remember(artwork) { mutableStateOf(false) }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 20.dp, bottom = 14.dp, start = 16.dp, end = 16.dp),
            ) {
                if (onSearch != null && searchValue != null && onSearchValueChange != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(40.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.White.copy(alpha = 0.14f))
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SymbolIcon(sf("magnifyingglass"), null, size = 18.dp, tint = DetailSecondaryGray)
                        Spacer(Modifier.width(8.dp))
                        BasicTextField(
                            value = searchValue,
                            onValueChange = onSearchValueChange,
                            singleLine = true,
                            textStyle = SfStyle(15.sp, 20.sp).copy(color = Color.White),
                            cursorBrush = SolidColor(DetailAccentGreen),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { onSearchImeAction?.invoke() }),
                            modifier = Modifier
                                .weight(1f)
                                .then(searchFocusRequester?.let { Modifier.focusRequester(it) } ?: Modifier),
                            decorationBox = { innerTextField ->
                                Box(contentAlignment = Alignment.CenterStart) {
                                    if (searchValue.text.isEmpty()) {
                                        Text(
                                            stringResource(R.string.search),
                                            style = SfStyle(15.sp, 20.sp),
                                            color = DetailSecondaryGray,
                                        )
                                    }
                                    innerTextField()
                                }
                            },
                        )
                    }
                    Spacer(Modifier.height(18.dp))
                }

                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(artworkSize)
                            .shadow(
                                elevation = 20.dp,
                                shape = RoundedCornerShape(6.dp),
                                clip = false,
                                ambientColor = Color.Black.copy(alpha = 0.45f),
                                spotColor = Color.Black.copy(alpha = 0.55f),
                            ),
                    ) {
                        Box(
                            modifier = Modifier
                                .sharedArtworkTarget()
                                .fillMaxSize()
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xFF242424)),
                            contentAlignment = Alignment.Center,
                        ) {
                            val seeded = SharedArtworkSeedImage(Modifier.fillMaxSize(), ContentScale.Crop)
                            if (artwork.isNullOrBlank() || artworkFailed) {
                                SymbolIcon(
                                    sf("music.note.list"),
                                    null,
                                    tint = Color.White.copy(alpha = 0.5f),
                                    size = 64.dp,
                                )
                            } else if (!seeded) {
                                AsyncImage(
                                    model = artwork,
                                    contentDescription = null,
                                    onError = { if (!seeded) artworkFailed = true },
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                            artworkOverlay?.invoke(this)
                        }
                        if (onEditCover != null) {
                            ContrastCircleButton(
                                Color.White,
                                onEditCover,
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(8.dp),
                                size = 34.dp,
                            ) {
                                SymbolIcon(
                                    sf("square.and.pencil"),
                                    stringResource(R.string.edit_playlist_cover),
                                    size = 16.dp,
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(20.dp))

                if (titleContent != null) {
                    titleContent()
                } else {
                    Text(
                        text = title,
                        style = SfStyle(24.sp, 29.sp, FontWeight.Bold),
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.sharedTitleTarget(),
                    )
                }

                if (!subtitle.isNullOrBlank() && subtitle != title) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = subtitle,
                        style = SfStyle(14.sp, 18.sp, FontWeight.SemiBold),
                        color = Color.White.copy(alpha = 0.90f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (metadata.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = metadata,
                        style = SfStyle(12.5.sp, 16.sp, FontWeight.Normal),
                        color = DetailSecondaryGray,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (!description.isNullOrBlank()) {
                    Spacer(Modifier.height(10.dp))
                    CompositionLocalProvider(LocalContentColor provides DetailSecondaryGray) {
                        ExpandableText(
                            description,
                            runs = descriptionRuns,
                            collapsedMaxLines = 2,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (onToggleSave != null) {
                        StreamSaveToggleButton(
                            isSaved = isSaved == true,
                            accentColor = DetailAccentGreen,
                            onClick = onToggleSave,
                            circleSize = 24.dp,
                            touchTargetSize = 40.dp,
                        )
                        Spacer(Modifier.width(4.dp))
                    }

                    if (onRightAction != null) {
                        val isCompletedCheck = rightSymbol == "checkmark"
                        DetailActionIconButton(
                            onClick = onRightAction,
                            contentDescription = stringResource(R.string.more_options),
                        ) {
                            SymbolIcon(
                                symbol = sf(
                                    when (rightSymbol) {
                                        "arrow.down" -> "arrow.down.circle"
                                        "checkmark" -> "arrow.down.circle.fill"
                                        else -> rightSymbol
                                    },
                                ),
                                contentDescription = null,
                                size = 24.dp,
                                tint = if (isCompletedCheck) DetailAccentGreen else DetailSecondaryGray,
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                    }

                    if (onSearch != null) {
                        DetailActionIconButton(
                            onClick = {
                                if (searchValue == null) onSearch() else searchFocusRequester?.requestFocus()
                            },
                            contentDescription = stringResource(R.string.search),
                        ) {
                            SymbolIcon(
                                symbol = sf("magnifyingglass"),
                                contentDescription = null,
                                size = 21.dp,
                                tint = if (searchValue != null) DetailAccentGreen else DetailSecondaryGray,
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                    }

                    if (onMoreAction != null) {
                        DetailActionIconButton(
                            onClick = onMoreAction,
                            contentDescription = stringResource(R.string.more_options),
                        ) {
                            SymbolIcon(
                                symbol = sf("ellipsis"),
                                contentDescription = null,
                                size = 22.dp,
                                tint = DetailSecondaryGray,
                            )
                        }
                    }

                    Spacer(Modifier.weight(1f))

                    DetailActionIconButton(
                        onClick = onShuffle,
                        enabled = enabled,
                        contentDescription = stringResource(R.string.shuffle),
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            SymbolIcon(
                                symbol = sf("shuffle"),
                                contentDescription = null,
                                size = 24.dp,
                                tint = if (enabled) DetailAccentGreen else DetailSecondaryGray.copy(alpha = 0.45f),
                            )
                            if (shuffleEnabled) {
                                Spacer(Modifier.height(2.dp))
                                Box(
                                    modifier = Modifier
                                        .size(4.dp)
                                        .clip(CircleShape)
                                        .background(DetailAccentGreen),
                                )
                            }
                        }
                    }

                    Spacer(Modifier.width(10.dp))

                    DetailGreenPlayFab(
                        playing = playing,
                        enabled = enabled,
                        onClick = onPlay,
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailActionIconButton(
    onClick: () -> Unit,
    contentDescription: String,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.88f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "detailActionScale",
    )
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(40.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClickLabel = contentDescription,
                onClick = onClick,
            ),
    ) {
        content()
    }
}

@Composable
private fun DetailGreenPlayFab(
    playing: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.91f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium),
        label = "detailPlayFabScale",
    )
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(52.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.45f
            }
            .clip(CircleShape)
            .background(DetailAccentGreen)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClickLabel = stringResource(if (playing) R.string.pause else R.string.play),
                onClick = onClick,
            ),
    ) {
        SymbolIcon(
            symbol = sf(if (playing) "pause.fill" else "play.fill"),
            contentDescription = null,
            tint = Color.Black,
            size = 22.dp,
        )
    }
}
