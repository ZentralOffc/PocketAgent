package app.pocketagent.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pocketagent.R
import app.pocketagent.ui.theme.MonoFamily
import app.pocketagent.ui.theme.Pa
import app.pocketagent.ui.theme.SansFamily

/** Shared radii. Surfaces 16, buttons 12, composer and chips are pills. */
val RadiusSurface = 16.dp
val RadiusButton = 12.dp

@Composable
fun LogoMark(size: Dp, modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(R.drawable.ic_logo),
        contentDescription = stringResource(R.string.app_name),
        modifier = modifier.size(size).clip(RoundedCornerShape(size * 0.22f)),
    )
}

@Composable
fun Hairline(modifier: Modifier = Modifier, color: Color = Pa.c.line) {
    Box(modifier.fillMaxWidth().height(1.dp).background(color))
}

/** 44dp touch target around a 22dp icon. */
@Composable
fun IconBtn(
    icon: ImageVector, description: String, onClick: () -> Unit,
    modifier: Modifier = Modifier, tint: Color = Pa.c.ink, enabled: Boolean = true,
) {
    Box(
        modifier.size(44.dp).clip(RoundedCornerShape(RadiusButton))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = if (enabled) tint else Pa.c.mute, modifier = Modifier.size(22.dp))
    }
}

/**
 * Top bar: left-aligned h1, optional back button, optional actions on the right.
 * Height stays compact so content dominates.
 */
@Composable
fun PaTopBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 60.dp).padding(start = if (onBack != null) 8.dp else 20.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            IconBtn(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.common_back), onBack)
        }
        Column(Modifier.weight(1f).padding(start = if (onBack != null) 4.dp else 0.dp, end = 8.dp)) {
            Text(
                title, color = Pa.c.ink, fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold,
                letterSpacing = (-0.3).sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(subtitle, color = Pa.c.mute, fontSize = 12.sp, lineHeight = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, fontFamily = MonoFamily)
            }
        }
        actions()
    }
}

/** Quiet group label above a GroupCard. Sentence case, no tracking. */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text, color = Pa.c.mute, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
        modifier = modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 8.dp),
    )
}

/** White 16dp surface that holds GroupRows separated by hairlines. */
@Composable
fun GroupCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.padding(horizontal = 16.dp).fillMaxWidth()
            .clip(RoundedCornerShape(RadiusSurface))
            .background(Pa.c.panel)
            .border(1.dp, Pa.c.line, RoundedCornerShape(RadiusSurface)),
        content = content,
    )
}

/**
 * Row for a GroupCard. If [onClick] is set and [trailing] is null, a chevron is drawn.
 * Pass showDivider=false for the last row of a card.
 */
@Composable
fun GroupRow(
    title: String,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    supportingMono: Boolean = false,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    leading: @Composable (() -> Unit)? = null,
    trailing: @Composable (RowScope.() -> Unit)? = null,
    showDivider: Boolean = true,
    titleColor: Color = Pa.c.ink,
) {
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth()
                .then(if (onClick != null && enabled) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
                .heightIn(min = 56.dp)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leading != null) {
                leading()
                Box(Modifier.width(12.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(title, color = if (enabled) titleColor else Pa.c.mute, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                if (supporting != null) {
                    Text(
                        supporting, color = Pa.c.mute, fontSize = 13.sp, lineHeight = 18.sp,
                        fontFamily = if (supportingMono) MonoFamily else SansFamily,
                    )
                }
            }
            if (trailing != null) trailing()
            else if (onClick != null && enabled) {
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = Pa.c.mute, modifier = Modifier.size(20.dp))
            }
        }
        if (showDivider) Hairline(Modifier.padding(start = 16.dp))
    }
}

/** Dark filled button. Danger variant uses the error colour. */
@Composable
fun FilledButton(
    text: String, onClick: () -> Unit, modifier: Modifier = Modifier,
    enabled: Boolean = true, danger: Boolean = false,
) {
    val bg = when { !enabled -> Pa.c.line; danger -> Pa.c.dan; else -> Pa.c.btn }
    val fg = when { !enabled -> Pa.c.mute; danger -> Color.White; else -> Pa.c.btnInk }
    Box(
        modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(RadiusButton)).background(bg)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = fg, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
    }
}

/** Secondary button: tint fill, ink text. */
@Composable
fun TonalButton(
    text: String, onClick: () -> Unit, modifier: Modifier = Modifier,
    enabled: Boolean = true, leading: ImageVector? = null,
) {
    Row(
        modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(RadiusButton))
            .background(if (enabled) Pa.c.tint else Pa.c.line)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (leading != null) {
            Icon(leading, null, tint = Pa.c.ink, modifier = Modifier.size(20.dp))
            Box(Modifier.width(8.dp))
        }
        Text(text, color = if (enabled) Pa.c.ink else Pa.c.mute, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun TextAction(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = Pa.c.acc) {
    Box(
        modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(RadiusButton))
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = color, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** Labelled text field on a white surface with a hairline border. */
@Composable
fun PaField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    secret: Boolean = false,
    mono: Boolean = false,
    singleLine: Boolean = true,
    keyboardType: KeyboardType = KeyboardType.Text,
    onDone: (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null,
) {
    Column(modifier.fillMaxWidth()) {
        Text(label, color = Pa.c.mute, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(bottom = 6.dp))
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp)
                .clip(RoundedCornerShape(RadiusButton)).background(Pa.c.panel)
                .border(1.dp, Pa.c.line, RoundedCornerShape(RadiusButton))
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f).padding(vertical = 12.dp)) {
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = singleLine,
                    textStyle = TextStyle(
                        color = Pa.c.ink, fontSize = if (mono) 14.sp else 16.sp,
                        fontFamily = if (mono) MonoFamily else SansFamily,
                    ),
                    cursorBrush = SolidColor(Pa.c.acc),
                    visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.None,
                        autoCorrectEnabled = false,
                        keyboardType = if (secret) KeyboardType.Password else keyboardType,
                        imeAction = if (onDone != null) ImeAction.Go else ImeAction.Default,
                    ),
                    keyboardActions = KeyboardActions(onGo = { onDone?.invoke() }),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (value.isEmpty() && placeholder.isNotEmpty()) {
                    Text(
                        placeholder, color = Pa.c.mute, fontSize = if (mono) 14.sp else 16.sp,
                        fontFamily = if (mono) MonoFamily else SansFamily,
                    )
                }
            }
            trailing?.invoke()
        }
    }
}

/** Segmented control: tint pill behind the selected option. */
@Composable
fun Segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(RadiusButton)).background(Pa.c.tint).padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        options.forEachIndexed { i, label ->
            val on = i == selected
            Box(
                Modifier.weight(1f).heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (on) Pa.c.panel else Color.Transparent)
                    .clickable(role = Role.Tab) { onSelect(i) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label, color = if (on) Pa.c.ink else Pa.c.mute, fontSize = 14.sp,
                    fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun PaSwitch(checked: Boolean, onChange: (Boolean) -> Unit, description: String, modifier: Modifier = Modifier) {
    val track = if (checked) Pa.c.ink else Pa.c.line
    val thumb = if (checked) Pa.c.bg else Pa.c.panel
    val on = stringResource(R.string.common_on)
    val off = stringResource(R.string.common_off)
    Box(
        modifier.heightIn(min = 44.dp).width(52.dp)
            .semantics {
                role = Role.Switch
                contentDescription = description
                stateDescription = if (checked) on else off
            }
            .clickable(role = Role.Switch) { onChange(!checked) },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.width(44.dp).height(26.dp).clip(RoundedCornerShape(13.dp)).background(track)) {
            Box(
                Modifier.align(if (checked) Alignment.CenterEnd else Alignment.CenterStart)
                    .padding(3.dp).size(20.dp).clip(CircleShape).background(thumb),
            )
        }
    }
}

/** Marks a real state only (connected, running, failed). */
@Composable
fun StatusDot(color: Color, modifier: Modifier = Modifier) {
    Box(modifier.size(8.dp).clip(CircleShape).background(color))
}

/**
 * Provider logo. Looks up a drawable named `provider_<id>` (the user drops the real brand
 * images into res/drawable). Falls back to a letter tile, never a drawn imitation of a logo.
 */
@Composable
fun ProviderLogo(providerId: String, name: String, size: Dp = 40.dp, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val resId = remember(providerId) {
        ctx.resources.getIdentifier("provider_" + providerId.lowercase().filter { it.isLetterOrDigit() }, "drawable", ctx.packageName)
    }
    val shape = RoundedCornerShape(size * 0.25f)
    if (resId != 0) {
        // Always a white tile: brand logos are usually transparent PNGs in dark or colour ink,
        // and would vanish on the dark theme's panel colour.
        Image(
            painter = painterResource(resId), contentDescription = name,
            contentScale = androidx.compose.ui.layout.ContentScale.Fit,
            modifier = modifier.size(size).clip(shape).background(Color.White)
                .border(1.dp, Pa.c.line, shape).padding(size * 0.16f),
        )
    } else {
        Box(
            modifier.size(size).clip(shape).background(Pa.c.tint),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                name.firstOrNull()?.uppercase() ?: "?", color = Pa.c.ink,
                fontSize = (size.value * 0.42f).sp, fontWeight = FontWeight.Bold,
            )
        }
    }
}

/** Empty state: says why it is empty and gives the one action that fills it. */
@Composable
fun EmptyState(
    title: String, body: String, modifier: Modifier = Modifier,
    actionLabel: String? = null, onAction: (() -> Unit)? = null,
) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, color = Pa.c.ink, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        Text(
            body, color = Pa.c.mute, fontSize = 14.sp, lineHeight = 21.sp, textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp, bottom = if (actionLabel != null) 20.dp else 0.dp),
        )
        if (actionLabel != null && onAction != null) FilledButton(actionLabel, onAction)
    }
}
