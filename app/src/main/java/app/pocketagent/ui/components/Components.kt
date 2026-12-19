package app.pocketagent.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pocketagent.R
import app.pocketagent.ui.theme.LogoGradient
import app.pocketagent.ui.theme.MonoFamily
import app.pocketagent.ui.theme.Pa
import app.pocketagent.ui.theme.PocketShape

@Composable
fun LogoMark(size: Dp, modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(R.drawable.ic_logo),
        contentDescription = "PocketAgent",
        modifier = modifier.size(size).clip(RoundedCornerShape(size * 0.22f)),
    )
}

/** Focal = gradient outline (once per screen). Otherwise a hairline. */
@Composable
fun Pocket(
    modifier: Modifier = Modifier,
    focal: Boolean = false,
    fill: Color = Pa.c.panel,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = PocketShape()
    val border = if (focal) Modifier.border(1.5.dp, LogoGradient, shape)
    else Modifier.border(1.dp, Pa.c.line, shape)
    Column(
        modifier = modifier.clip(shape).background(fill).then(border).padding(16.dp),
        content = content,
    )
}

@Composable
fun Hairline(modifier: Modifier = Modifier, color: Color = Pa.c.line) {
    Box(modifier.fillMaxWidth().height(1.dp).background(color))
}

@Composable
fun ScreenTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text, color = Pa.c.ink, fontSize = 32.sp, lineHeight = 36.sp,
        fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp,
        modifier = modifier.padding(horizontal = 20.dp),
    )
}

@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(top = 24.dp)) {
        Text(
            text, color = Pa.c.mute, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
        )
        Hairline(Modifier.padding(horizontal = 20.dp), Pa.c.ink)
    }
}

/** Plain list row: title, optional supporting line, optional trailing slot. Hairline below. */
@Composable
fun ListRow(
    title: String,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    supportingColor: Color = Pa.c.mute,
    onClick: (() -> Unit)? = null,
    trailing: @Composable (RowScope.() -> Unit)? = null,
) {
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
                .heightIn(min = 56.dp)
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, color = Pa.c.ink, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                if (supporting != null) {
                    Text(supporting, color = supportingColor, fontSize = 13.sp, lineHeight = 18.sp)
                }
            }
            trailing?.invoke(this)
            if (trailing == null && onClick != null) {
                androidx.compose.material3.Icon(
                    androidx.compose.material.icons.Icons.AutoMirrored.Outlined.KeyboardArrowRight, null,
                    tint = Pa.c.mute, modifier = Modifier.size(20.dp),
                )
            }
        }
        Hairline(Modifier.padding(horizontal = 20.dp))
    }
}

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val bg = if (enabled) Pa.c.btn else Pa.c.line
    val fg = if (enabled) Pa.c.btnInk else Pa.c.mute
    Box(
        modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = fg, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun OutlineButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = Pa.c.ink,
) {
    Box(
        modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .border(BorderStroke(1.5.dp, color), RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = color, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun LinkText(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = Pa.c.acc) {
    Box(
        modifier.heightIn(min = 44.dp).clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(text, color = color, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** 44dp touch target around a 22dp icon. */
@Composable
fun IconBtn(icon: androidx.compose.ui.graphics.vector.ImageVector, description: String, onClick: () -> Unit, modifier: Modifier = Modifier, tint: Color = Pa.c.ink) {
    Box(
        modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.material3.Icon(icon, contentDescription = description, tint = tint, modifier = Modifier.size(22.dp))
    }
}

@Composable
fun UnderlineField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    secret: Boolean = false,
    mono: Boolean = false,
    onDone: (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null,
) {
    Column(modifier.fillMaxWidth()) {
        Text(label, color = Pa.c.mute, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        Row(Modifier.fillMaxWidth().heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = TextStyle(
                        color = Pa.c.ink, fontSize = 16.sp,
                        fontFamily = if (mono) MonoFamily else androidx.compose.ui.text.font.FontFamily.Default,
                    ),
                    cursorBrush = SolidColor(Pa.c.acc),
                    visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
                    keyboardOptions = KeyboardOptions(
                        capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.None,
                        autoCorrectEnabled = false,
                        keyboardType = if (secret) androidx.compose.ui.text.input.KeyboardType.Password else androidx.compose.ui.text.input.KeyboardType.Text,
                        imeAction = if (onDone != null) androidx.compose.ui.text.input.ImeAction.Go else androidx.compose.ui.text.input.ImeAction.Default,
                    ),
                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(onGo = { onDone?.invoke() }),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (value.isEmpty() && placeholder.isNotEmpty()) {
                    Text(placeholder, color = Pa.c.mute, fontSize = 16.sp)
                }
            }
            trailing?.invoke()
        }
        Hairline(color = Pa.c.ink)
    }
}

/** Text tabs with an underline on the active one. */
@Composable
fun TabsRow(items: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
        items.forEachIndexed { i, label ->
            val on = i == selected
            Column(
                Modifier
                    .heightIn(min = 44.dp)
                    .clickable(role = Role.Tab) { onSelect(i) },
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    label, color = if (on) Pa.c.ink else Pa.c.mute, fontSize = 15.sp,
                    fontWeight = if (on) FontWeight.Bold else FontWeight.Medium,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
                Box(Modifier.height(2.dp).width(24.dp).background(if (on) Pa.c.ink else Color.Transparent))
            }
        }
    }
}

/** Square-ish switch from the prototype: 8dp track radius, 5dp thumb. */
@Composable
fun PaSwitch(checked: Boolean, onChange: (Boolean) -> Unit, description: String, modifier: Modifier = Modifier) {
    val track = if (checked) Pa.c.ink else Pa.c.line
    val thumb = if (checked) Pa.c.bg else Pa.c.panel
    Box(
        modifier
            .heightIn(min = 44.dp)
            .width(52.dp)
            .semantics {
                role = Role.Switch
                contentDescription = description
                stateDescription = if (checked) "Aktif" else "Mati"
            }
            .clickable(role = Role.Switch) { onChange(!checked) },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.width(44.dp).height(26.dp).clip(RoundedCornerShape(8.dp)).background(track)) {
            Box(
                Modifier
                    .align(if (checked) Alignment.CenterEnd else Alignment.CenterStart)
                    .padding(3.dp)
                    .size(20.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(thumb),
            )
        }
    }
}

@Composable
fun BackBar(title: String, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp).height(56.dp), verticalAlignment = Alignment.CenterVertically) {
        IconBtn(androidx.compose.material.icons.Icons.AutoMirrored.Outlined.ArrowBack, "Kembali", onBack)
    }
    ScreenTitle(title)
}
