package com.example

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.AppScreen
import com.example.model.ExportState
import com.example.ui.SlideSheetViewModel
import com.example.ui.screens.ChooseLayoutScreen
import com.example.ui.screens.EditPagesScreen
import com.example.ui.screens.ExportSuccessScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.PreviewAndSaveScreen
import com.example.ui.theme.SlideSheetTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SlideSheetTheme {
                val vm: SlideSheetViewModel = viewModel()
                val state by vm.uiState.collectAsStateWithLifecycle()

                // System PDF document picker (ACTION_OPEN_DOCUMENT with multi-select, zero storage permission)
                val openPdfLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenMultipleDocuments()
                ) { uris: List<Uri> ->
                    if (uris.isNotEmpty()) {
                        vm.loadPdfs(uris)
                    }
                }

                Crossfade(
                    targetState = state.currentScreen,
                    animationSpec = tween(durationMillis = 200),
                    label = "screen_transition"
                ) { screen ->
                    when (screen) {
                        AppScreen.HOME -> {
                            HomeScreen(
                                isLoadingPdf = state.isLoadingPdf,
                                errorMessage = state.homeError,
                                onChoosePdf = {
                                    openPdfLauncher.launch(arrayOf("application/pdf"))
                                },
                                onDismissError = vm::clearHomeError
                            )
                        }

                        AppScreen.EDIT_PAGES -> {
                            EditPagesScreen(
                                state = state,
                                onLoadThumbnail = vm::loadThumbnail,
                                onToggleGridList = vm::toggleGridListView,
                                onToggleSlideRemoved = vm::toggleSlideRemoved,
                                onInsertBlank = vm::insertBlankRelativeTo,
                                onChangeBlankStyle = vm::setBlankStyle,
                                onDeleteBlank = vm::deleteBlank,
                                onSetColourFix = vm::setSlideColourFix,
                                onBack = { vm.goBack() },
                                onContinue = { vm.navigateTo(AppScreen.CHOOSE_LAYOUT) }
                            )
                        }

                        AppScreen.CHOOSE_LAYOUT -> {
                            ChooseLayoutScreen(
                                state = state,
                                onSelectTab = vm::setLayoutTab,
                                onSelectFilter = vm::setTemplateFilter,
                                onSelectTemplate = vm::selectTemplate,
                                onResetCustom = vm::resetCustomLayout,
                                onSetOrientation = vm::setOrientation,
                                onSetRows = vm::setRows,
                                onSetCols = vm::setCols,
                                onSetMarginMm = vm::setMarginMm,
                                onSetGapMm = vm::setGapMm,
                                onSetSlideOrder = vm::setSlideOrder,
                                onSetShowPageNumbers = vm::setShowPageNumbers,
                                onSetNotesArea = vm::setNotesArea,
                                onBack = { vm.goBack() },
                                onContinue = { vm.navigateTo(AppScreen.PREVIEW_AND_SAVE) }
                            )
                        }

                        AppScreen.PREVIEW_AND_SAVE -> {
                            PreviewAndSaveScreen(
                                state = state,
                                onRenderPreviewPage = vm::renderPreviewPage,
                                onSetColorMode = vm::setColorMode,
                                onSetSlideBorder = vm::setSlideBorder,
                                onSetBackgroundRemoval = vm::setBackgroundRemoval,
                                onSetCleanLevel = vm::setCleanLevel,
                                onSetExportDpi = vm::setExportDpi,
                                onBuildAndSave = vm::startExport,
                                onCancelExport = vm::cancelExport,
                                onDismissError = vm::dismissExportError,
                                onBack = { vm.goBack() }
                            )
                        }

                        AppScreen.EXPORT_SUCCESS -> {
                            val success = state.exportState as? ExportState.Success
                            if (success != null) {
                                ExportSuccessScreen(
                                    success = success,
                                    onOpenPdf = { openSavedPdf(success.uri) },
                                    onSharePdf = { shareSavedPdf(success.uri, success.fileName) },
                                    onBackToHome = vm::resetToHome
                                )
                            } else {
                                vm.resetToHome()
                            }
                        }
                    }
                }
            }
        }
    }

    private fun openSavedPdf(uri: Uri) {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(
                this,
                "No PDF viewer app found. File is saved in Downloads.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun shareSavedPdf(uri: Uri, fileName: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, fileName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(Intent.createChooser(intent, "Share PDF"))
    }
}
