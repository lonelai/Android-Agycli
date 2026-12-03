package com.antigravity.client.ui.components

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Difference
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

/**
 * 模糊半透明圆形顶栏控件：
 * - Android 12+ 使用硬件 RenderEffect 高斯模糊 + 半透明玻璃底色 + 高光细描边
 * - 低版本自动优雅降级为高质感半透明磨砂圆形控件
 */
@Composable
fun FrostedCircleButton(
    icon: ImageVector,
    contentDescription: String,
    isDark: Boolean,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    badgeColor: Color? = null,
    onClick: () -> Unit
) {
    val glassFill = if (isDark) {
        Color(0xFF1D2230).copy(alpha = 0.56f)
    } else {
        Color(0xFFFFFFFF).copy(alpha = 0.64f)
    }
    val glassBorder = if (isDark) {
        Color.White.copy(alpha = 0.18f)
    } else {
        Color.White.copy(alpha = 0.78f)
    }

    Box(
        modifier = Modifier
            .size(44.dp)
            .shadow(
                elevation = if (isDark) 8.dp else 10.dp,
                shape = CircleShape,
                ambientColor = Color.Black.copy(alpha = 0.18f),
                spotColor = Color.Black.copy(alpha = 0.18f)
            )
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        // 独立模糊半透明玻璃底层（避免模糊前景图标）
        val blurMod = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Modifier.matchParentSize().blur(18.dp)
        } else {
            Modifier.matchParentSize()
        }
        Box(
            modifier = blurMod
                .background(glassFill, CircleShape)
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .border(1.dp, glassBorder, CircleShape)
        )
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
        if (badgeColor != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(9.dp)
                    .size(8.dp)
                    .background(badgeColor, CircleShape)
            )
        }
    }
}

@Composable
fun FloatingGlassTopBar(
    isDark: Boolean,
    bridgeConnected: Boolean,
    onOpenSessions: () -> Unit,
    onWakeTermux: () -> Unit,
    onOpenDiff: () -> Unit,
    onToggleTheme: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FrostedCircleButton(
                icon = Icons.Rounded.Menu,
                contentDescription = "会话与工作区",
                isDark = isDark,
                onClick = onOpenSessions
            )
            FrostedCircleButton(
                icon = Icons.Rounded.Terminal,
                contentDescription = "本地 Ubuntu 桥接状态",
                isDark = isDark,
                badgeColor = if (bridgeConnected) Color(0xFF22C55E) else Color(0xFFF59E0B),
                onClick = onWakeTermux
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FrostedCircleButton(
                icon = Icons.Rounded.Difference,
                contentDescription = "查看 Diff 变更",
                isDark = isDark,
                onClick = onOpenDiff
            )
            FrostedCircleButton(
                icon = if (isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                contentDescription = "切换明暗模式",
                isDark = isDark,
                onClick = onToggleTheme
            )
            FrostedCircleButton(
                icon = Icons.Rounded.Tune,
                contentDescription = "权限与设置",
                isDark = isDark,
                onClick = onOpenSettings
            )
        }
    }
}
