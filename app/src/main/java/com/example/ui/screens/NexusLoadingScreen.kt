package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTimeFilled
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.CappuccinoRosterDefaults
import com.example.ui.theme.CremaGold
import com.example.ui.theme.EspressoDark
import com.example.ui.theme.EspressoMedium

@Composable
fun NexusLoadingScreen(
    employeeName: String,
    subtitle: String = "Syncing Cappuccino Family LLC records…"
) {
    val resolvedName = employeeName.trim().ifBlank { "Team Member" }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(EspressoDark, EspressoMedium, EspressoDark)
                )
            )
            .padding(28.dp)
            .testTag("nexus_loading_screen"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(CremaGold.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.AccessTimeFilled,
                    contentDescription = "Nexus Clock In App",
                    tint = CremaGold,
                    modifier = Modifier.size(46.dp)
                )
            }

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = CremaGold.copy(alpha = 0.20f)
            ) {
                Text(
                    text = CappuccinoRosterDefaults.COMPANY_NAME.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFF3D2B3),
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }

            Text(
                text = CappuccinoRosterDefaults.NEXUS_BRAND_NAME,
                style = MaterialTheme.typography.displayMedium,
                color = Color.White,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "Welcome, $resolvedName",
                style = MaterialTheme.typography.titleLarge,
                color = Color(0xFFE6A972),
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            CircularProgressIndicator(
                color = CremaGold,
                trackColor = Color.White.copy(alpha = 0.14f),
                strokeWidth = 3.dp,
                modifier = Modifier.size(34.dp)
            )

            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFD9C0AC),
                textAlign = TextAlign.Center
            )
        }
    }
}
