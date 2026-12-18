package com.sergiovlezh.intervaltimer.ui.menu

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.sergiovlezh.intervaltimer.BuildConfig
import com.sergiovlezh.intervaltimer.R
import com.sergiovlezh.intervaltimer.ui.theme.IntervalTimerTheme
import com.sergiovlezh.intervaltimer.ui.theme.IntervalTimerThemeTokens

private const val SUPPORT_URL = "https://buymeacoffee.com"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MenuScreen(
  onSettingsClick: () -> Unit = {},
  onFaqClick: () -> Unit = {},
  onAboutClick: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val phaseColors = IntervalTimerThemeTokens.phaseColors
  val context = LocalContext.current

  Column(modifier = modifier.fillMaxSize()) {
    TopAppBar(
      title = {
        Text(
          text = stringResource(R.string.tab_menu),
          style = MaterialTheme.typography.headlineSmall,
        )
      },
      colors = TopAppBarDefaults.topAppBarColors(
        containerColor = MaterialTheme.colorScheme.background,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
      ),
    )

    Column(
      modifier = Modifier
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 16.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
          containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
      ) {
        Row(
          modifier = Modifier.padding(16.dp),
          horizontalArrangement = Arrangement.spacedBy(16.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Surface(
            modifier = Modifier.size(48.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(Icons.Rounded.Timer, contentDescription = null)
            }
          }
          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = stringResource(R.string.app_name),
              style = MaterialTheme.typography.titleLarge,
            )
            Text(
              text = stringResource(R.string.menu_version_badge, BuildConfig.VERSION_NAME),
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      MenuHubCard(
        icon = Icons.Rounded.Settings,
        iconContainer = MaterialTheme.colorScheme.primaryContainer,
        iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
        title = stringResource(R.string.menu_settings_title),
        subtitle = stringResource(R.string.menu_settings_subtitle),
        onClick = onSettingsClick,
      )

      MenuHubCard(
        icon = Icons.AutoMirrored.Rounded.HelpOutline,
        iconContainer = MaterialTheme.colorScheme.surfaceContainerHigh,
        iconTint = MaterialTheme.colorScheme.onSurface,
        title = stringResource(R.string.menu_faq_title),
        subtitle = stringResource(R.string.menu_faq_subtitle),
        onClick = onFaqClick,
      )

      MenuHubCard(
        icon = Icons.Rounded.Code,
        iconContainer = MaterialTheme.colorScheme.surfaceContainerHigh,
        iconTint = MaterialTheme.colorScheme.onSurface,
        title = stringResource(R.string.menu_about_title),
        subtitle = stringResource(R.string.menu_about_subtitle),
        onClick = onAboutClick,
      )

      Card(
        onClick = {
          runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(SUPPORT_URL)))
          }
        },
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
          containerColor = phaseColors.preparationContainer,
        ),
      ) {
        Row(
          modifier = Modifier.padding(16.dp),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Surface(
            modifier = Modifier.size(44.dp),
            shape = CircleShape,
            color = phaseColors.preparation,
            contentColor = phaseColors.onPreparation,
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(Icons.Rounded.LocalCafe, contentDescription = null)
            }
          }
          Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            Text(
              text = stringResource(R.string.menu_support_title),
              style = MaterialTheme.typography.titleMedium,
              color = phaseColors.onPreparationContainer,
            )
            Text(
              text = stringResource(R.string.menu_support_subtitle),
              style = MaterialTheme.typography.bodyMedium,
              color = phaseColors.onPreparationContainer.copy(alpha = 0.85f),
            )
          }
          Surface(
            shape = CircleShape,
            color = phaseColors.preparation,
          ) {
            Text(
              text = stringResource(R.string.menu_support_action),
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
              style = MaterialTheme.typography.labelLarge,
              color = phaseColors.onPreparation,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun MenuHubCard(
  icon: ImageVector,
  iconContainer: Color,
  iconTint: Color,
  title: String,
  subtitle: String,
  onClick: () -> Unit,
) {
  Card(
    onClick = onClick,
    modifier = Modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(
      containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ),
  ) {
    Row(
      modifier = Modifier.padding(16.dp),
      horizontalArrangement = Arrangement.spacedBy(16.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Surface(
        modifier = Modifier.size(44.dp),
        shape = CircleShape,
        color = iconContainer,
        contentColor = iconTint,
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(icon, contentDescription = null)
        }
      }
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Icon(
        imageVector = Icons.Rounded.ChevronRight,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Preview(showBackground = true)
@Composable
private fun MenuScreenPreview() {
  IntervalTimerTheme {
    MenuScreen()
  }
}
