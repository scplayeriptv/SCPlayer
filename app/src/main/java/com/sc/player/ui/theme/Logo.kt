package com.sc.player.ui.theme

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sc.player.R

/** شعار SC Player — الختم الملكي الذهبي (نفس أيقونة التطبيق). */
@Composable
fun SCLogo(logoSize: Dp = 44.dp) {
    Image(
        painter = painterResource(R.drawable.sc_logo_seal),
        contentDescription = "SC Player",
        modifier = Modifier.size(logoSize).clip(CircleShape),
    )
}
