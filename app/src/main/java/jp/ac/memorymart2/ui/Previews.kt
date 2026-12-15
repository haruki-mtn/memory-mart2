package jp.ac.memorymart2.ui

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import jp.ac.memorymart2.R
import jp.ac.memorymart2.ui.theme.MemoryMartTheme

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun NavigationPreview() {
    MemoryMartTheme { MemoryMartBottomBar(Tab.Home) {} }
}

@Preview(showBackground = true, widthDp = 168)
@Composable
private fun CardPreview() {
    MemoryMartTheme {
        MemoryCard(stringResource(R.string.welcome), stringResource(R.string.name),
            stringResource(R.string.minutes, 12), 3, audio = true, hidden = false, open = {}) {
            DefaultCover("preview", Modifier.fillMaxSize(), "1")
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun CoversPreview() {
    MemoryMartTheme {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(3) { DefaultCover("preview", Modifier.size(96.dp), (it * 12).toString()) }
        }
    }
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun CtaPreview() {
    MemoryMartTheme { PrimaryButton(R.string.take) {} }
}

@Preview(showBackground = true)
@Composable
private fun ChipsPreview() {
    MemoryMartTheme {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip(stringResource(R.string.newest), true) {}
            Chip(stringResource(R.string.popular), false) {}
        }
    }
}
