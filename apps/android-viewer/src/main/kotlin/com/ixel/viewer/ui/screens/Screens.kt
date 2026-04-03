package com.ixel.viewer.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ixel.contracts.*
import com.ixel.viewer.ui.theme.IxelColors

// ─────────────────────────────────────────────────────────────────────────────
// Shared components
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun IxelTopBar(title: String, subtitle: String? = null, onBack: (() -> Unit)? = null, actions: @Composable RowScope.() -> Unit = {}) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(IxelColors.DeepForest)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = IxelColors.TextDim)
                }
                Spacer(Modifier.width(4.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleLarge.copy(color = IxelColors.IxelGreen, letterSpacing = 0.15.sp))
                if (subtitle != null) {
                    Text(subtitle, style = MaterialTheme.typography.labelSmall.copy(color = IxelColors.TextDim), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Row(content = actions)
        }
        Divider(color = IxelColors.BorderSubtle, thickness = 1.dp)
    }
}

@Composable
fun IssueBadge(severity: IssueSeverity) {
    val (color, label) = when (severity) {
        IssueSeverity.CRITICAL -> IxelColors.CriticalRed to "CRÍTICO"
        IssueSeverity.WARNING -> IxelColors.WarningCopper to "ADVERTENCIA"
        IssueSeverity.INFO -> IxelColors.InfoYellow to "INFO"
    }
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = color,
        modifier = Modifier
            .background(color.copy(alpha = 0.12f), RoundedCornerShape(4.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    )
}

@Composable
fun NodeColorDot(kind: SymbolKind, modifier: Modifier = Modifier) {
    val color = when (kind) {
        SymbolKind.CLASS, SymbolKind.SEALED_CLASS -> IxelColors.NodeClass
        SymbolKind.INTERFACE -> IxelColors.NodeInterface
        SymbolKind.OBJECT, SymbolKind.COMPANION_OBJECT -> IxelColors.NodeObject
        SymbolKind.DATA_CLASS -> IxelColors.IxelGreen
        SymbolKind.FUNCTION, SymbolKind.EXTENSION_FUNCTION -> IxelColors.NodeFunction
        SymbolKind.PROPERTY, SymbolKind.EXTENSION_PROPERTY -> IxelColors.NodeProperty
        else -> IxelColors.TextDim
    }
    Box(
        modifier = modifier
            .size(8.dp)
            .background(color, CircleShape)
    )
}

@Composable
fun LoadingScreen() {
    Box(Modifier.fillMaxSize().background(IxelColors.ObsidianBlack), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            CircularProgressIndicator(color = IxelColors.IxelGreen)
            Text("IXEL está leyendo la estructura…", style = MaterialTheme.typography.labelMedium.copy(color = IxelColors.TextDim))
        }
    }
}

@Composable
fun ErrorScreen(message: String, onRetry: () -> Unit) {
    Box(Modifier.fillMaxSize().background(IxelColors.ObsidianBlack), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.padding(32.dp)) {
            Icon(Icons.Default.Warning, contentDescription = null, tint = IxelColors.CriticalRed, modifier = Modifier.size(48.dp))
            Text(message, style = MaterialTheme.typography.bodyMedium.copy(color = IxelColors.TextPrimary), maxLines = 3)
            TextButton(onClick = onRetry) {
                Text("REINTENTAR", color = IxelColors.IxelGreen, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Screen 1 — Projects
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun ProjectsScreen(
    onProjectClick: (String) -> Unit,
    viewModel: ProjectsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Column(modifier = Modifier.fillMaxSize().background(IxelColors.ObsidianBlack)) {
        IxelTopBar(title = "IXEL", subtitle = "La Tejedora de la Estructura")

        when (val s = state) {
            is ProjectsUiState.Loading -> LoadingScreen()
            is ProjectsUiState.Error -> ErrorScreen(s.message) { viewModel.loadProjects() }
            is ProjectsUiState.Success -> {
                if (s.projects.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Icon(Icons.Default.FolderOpen, contentDescription = null, tint = IxelColors.TextMuted, modifier = Modifier.size(64.dp))
                            Text("Sin proyectos indexados", style = MaterialTheme.typography.bodyMedium.copy(color = IxelColors.TextDim))
                            Text("Usa POST /projects/ingest en la API", style = MaterialTheme.typography.labelSmall.copy(color = IxelColors.TextMuted))
                        }
                    }
                } else {
                    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(s.projects) { project ->
                            ProjectCard(project = project, onClick = { onProjectClick(project.id) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ProjectCard(project: ProjectRecord, onClick: () -> Unit) {
    val statusColor = when (project.status) {
        ProjectStatus.INDEXED -> IxelColors.IxelGreen
        ProjectStatus.INDEXING -> IxelColors.WarningCopper
        ProjectStatus.ERROR -> IxelColors.CriticalRed
        ProjectStatus.PENDING -> IxelColors.TextDim
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(IxelColors.DeepForest, RoundedCornerShape(10.dp))
            .border(1.dp, IxelColors.BorderSubtle, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Box(modifier = Modifier.fillMaxWidth().height(3.dp).background(statusColor, RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp)))
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.size(6.dp).background(statusColor, CircleShape))
                Text(project.name, style = MaterialTheme.typography.titleMedium.copy(color = Color(0xFFE8F5F0)), modifier = Modifier.weight(1f))
                Text(project.status.name, style = MaterialTheme.typography.labelSmall.copy(color = IxelColors.TextDim))
            }
            Text(project.rootPath, style = MaterialTheme.typography.labelSmall.copy(color = IxelColors.TextMuted), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatChip("${project.fileCount} archivos", IxelColors.IxelGreenDim, IxelColors.IxelGreen)
                StatChip("${project.symbolCount} símbolos", IxelColors.IxelGreenDim, IxelColors.IxelGreen)
                if (project.issueCount > 0) {
                    StatChip("${project.issueCount} issues", IxelColors.CriticalRedDim, IxelColors.CriticalRed)
                }
            }
        }
    }
}

@Composable
fun StatChip(label: String, bg: Color, fg: Color) {
    Text(label, style = MaterialTheme.typography.labelSmall.copy(color = fg), modifier = Modifier.background(bg, RoundedCornerShape(4.dp)).padding(horizontal = 8.dp, vertical = 3.dp))
}

// ─────────────────────────────────────────────────────────────────────────────
// Screen 2 — Tree
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun TreeScreen(
    projectId: String,
    onSymbolClick: (String) -> Unit,
    onIssuesClick: () -> Unit,
    onDiffClick: () -> Unit,
    onBack: () -> Unit,
    viewModel: TreeViewModel = hiltViewModel()
) {
    LaunchedEffect(projectId) { viewModel.load(projectId) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Column(modifier = Modifier.fillMaxSize().background(IxelColors.ObsidianBlack)) {
        when (val s = state) {
            is TreeUiState.Loading -> { IxelTopBar("Árbol", onBack = onBack); LoadingScreen() }
            is TreeUiState.Error -> { IxelTopBar("Error", onBack = onBack); ErrorScreen(s.message) { viewModel.load(projectId) } }
            is TreeUiState.Success -> {
                IxelTopBar(
                    title = s.project.name,
                    subtitle = "${s.graph.symbols.size} símbolos · ${s.balance.issueCount} issues",
                    onBack = onBack
                ) {
                    IconButton(onClick = { viewModel.reindex(projectId) }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Reindexar", tint = IxelColors.IxelGreen)
                    }
                }

                // Balance bar
                BalanceBar(balance = s.balance, onIssuesClick = onIssuesClick, onDiffClick = onDiffClick)

                // Symbol list grouped by file
                val byFile = s.graph.symbols.groupBy { it.fileId }
                LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    byFile.forEach { (fileId, symbols) ->
                        item {
                            Text(
                                fileId.substringAfterLast(":").ifEmpty { fileId },
                                style = MaterialTheme.typography.labelMedium.copy(color = IxelColors.TextDim, letterSpacing = 0.1.sp),
                                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                            )
                        }
                        items(symbols) { symbol ->
                            SymbolRow(symbol = symbol, onClick = { onSymbolClick(symbol.id) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BalanceBar(balance: BalanceResponse, onIssuesClick: () -> Unit, onDiffClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().background(IxelColors.ForestSurface).padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        StatChip("${balance.totalSymbols} símb.", IxelColors.IxelGreenDim, IxelColors.IxelGreen)
        if (balance.criticalCount > 0) {
            Box(Modifier.clickable(onClick = onIssuesClick)) {
                StatChip("${balance.criticalCount} críticos", IxelColors.CriticalRedDim, IxelColors.CriticalRed)
            }
        }
        if (balance.warningCount > 0) {
            StatChip("${balance.warningCount} advertencias", IxelColors.WarningCopperDim, IxelColors.WarningCopper)
        }
        Spacer(Modifier.weight(1f))
        TextButton(onClick = onDiffClick) {
            Text("DIFF", style = MaterialTheme.typography.labelMedium.copy(color = IxelColors.TextDim))
        }
    }
}

@Composable
fun SymbolRow(symbol: SymbolRecord, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(IxelColors.DeepForest, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        NodeColorDot(symbol.kind)
        Column(modifier = Modifier.weight(1f)) {
            Text(symbol.simpleName, style = MaterialTheme.typography.bodyMedium.copy(color = Color(0xFFE8F5F0)))
            if (symbol.signature != null) {
                Text(symbol.signature, style = MaterialTheme.typography.labelSmall.copy(color = IxelColors.TextMuted), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Text(symbol.kind.name.lowercase().replace("_", " "), style = MaterialTheme.typography.labelSmall.copy(color = IxelColors.TextMuted))
        if (symbol.isOverride) {
            Text("override", style = MaterialTheme.typography.labelSmall.copy(color = IxelColors.WarningCopper))
        }
        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = IxelColors.TextMuted, modifier = Modifier.size(16.dp))
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Screen 3 — Issues
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun IssuesScreen(
    projectId: String,
    onBack: () -> Unit,
    viewModel: IssuesViewModel = hiltViewModel()
) {
    LaunchedEffect(projectId) { viewModel.load(projectId) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Column(modifier = Modifier.fillMaxSize().background(IxelColors.ObsidianBlack)) {
        IxelTopBar("Issues", onBack = onBack)

        when (val s = state) {
            is IssuesUiState.Loading -> LoadingScreen()
            is IssuesUiState.Error -> ErrorScreen(s.message) { viewModel.load(projectId) }
            is IssuesUiState.Success -> {
                if (s.issues.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = IxelColors.IxelGreen, modifier = Modifier.size(64.dp))
                            Text("El libro contable está en balance", style = MaterialTheme.typography.bodyMedium.copy(color = IxelColors.IxelGreen))
                            Text("Sin inconsistencias detectadas", style = MaterialTheme.typography.labelSmall.copy(color = IxelColors.TextDim))
                        }
                    }
                } else {
                    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        item {
                            Text("${s.issues.size} inconsistencias detectadas", style = MaterialTheme.typography.labelMedium.copy(color = IxelColors.TextDim), modifier = Modifier.padding(bottom = 4.dp))
                        }
                        items(s.issues) { issue ->
                            IssueCard(issue = issue)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun IssueCard(issue: IssueRecord) {
    val borderColor = when (issue.severity) {
        IssueSeverity.CRITICAL -> IxelColors.CriticalRed
        IssueSeverity.WARNING -> IxelColors.WarningCopper
        IssueSeverity.INFO -> IxelColors.InfoYellow
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(IxelColors.DeepForest, RoundedCornerShape(8.dp))
            .border(
                width = 1.dp,
                color = IxelColors.BorderSubtle,
                shape = RoundedCornerShape(8.dp)
            )
    ) {
        Box(modifier = Modifier.fillMaxWidth().height(3.dp).background(borderColor, RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp)))
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                IssueBadge(issue.severity)
                Text(issue.kind.name, style = MaterialTheme.typography.titleMedium.copy(color = Color(0xFFE8F5F0)))
            }
            Text(issue.symbolName, style = MaterialTheme.typography.bodyMedium.copy(color = IxelColors.TextPrimary))
            Text(issue.evidence, style = MaterialTheme.typography.bodyMedium.copy(color = IxelColors.TextDim), maxLines = 3, overflow = TextOverflow.Ellipsis)
            Text(
                "${issue.fileRelativePath}${if (issue.line != null) ":${issue.line}" else ""}",
                style = MaterialTheme.typography.labelSmall.copy(color = IxelColors.TextMuted)
            )
            Text(
                "→ ${issue.suggestedAction}",
                style = MaterialTheme.typography.labelMedium.copy(color = IxelColors.WarningCopper)
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Screen 4 — Diff
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun DiffScreen(
    projectId: String,
    onBack: () -> Unit,
    viewModel: DiffViewModel = hiltViewModel()
) {
    LaunchedEffect(projectId) { viewModel.load(projectId) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Column(modifier = Modifier.fillMaxSize().background(IxelColors.ObsidianBlack)) {
        IxelTopBar("Diff", onBack = onBack)

        when (val s = state) {
            is DiffUiState.Loading -> LoadingScreen()
            is DiffUiState.Error -> ErrorScreen(s.message) { viewModel.load(projectId) }
            is DiffUiState.Success -> {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 16.dp)) {
                        Text(s.diff.fromSnapshotId.take(16), style = MaterialTheme.typography.labelSmall.copy(color = IxelColors.TextDim))
                        Text("→", color = IxelColors.IxelGreen)
                        Text(s.diff.toSnapshotId.take(16), style = MaterialTheme.typography.labelSmall.copy(color = IxelColors.IxelGreen))
                    }
                }
                if (s.diff.entries.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Sin cambios entre snapshots", style = MaterialTheme.typography.bodyMedium.copy(color = IxelColors.TextDim))
                    }
                } else {
                    LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(s.diff.entries) { entry ->
                            DiffEntryCard(entry = entry)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DiffEntryCard(entry: DiffEntry) {
    val (typeColor, typeLabel) = when (entry.type) {
        DiffEntryType.SYMBOL_ADDED -> IxelColors.IxelGreen to "AÑADIDO"
        DiffEntryType.SYMBOL_REMOVED -> IxelColors.CriticalRed to "ELIMINADO"
        DiffEntryType.SYMBOL_MODIFIED -> IxelColors.WarningCopper to "MODIFICADO"
        DiffEntryType.RELATION_ADDED -> IxelColors.IxelGreen to "RELACIÓN +"
        DiffEntryType.RELATION_REMOVED -> IxelColors.CriticalRed to "RELACIÓN -"
        DiffEntryType.SIGNATURE_CHANGED -> IxelColors.WarningCopper to "FIRMA CAMBIADA"
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(IxelColors.DeepForest, RoundedCornerShape(8.dp))
            .border(1.dp, IxelColors.BorderSubtle, RoundedCornerShape(8.dp))
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().background(IxelColors.ForestSurface, RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp)).padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(typeLabel, style = MaterialTheme.typography.labelSmall.copy(color = typeColor), modifier = Modifier.background(typeColor.copy(alpha = 0.12f), RoundedCornerShape(4.dp)).padding(horizontal = 8.dp, vertical = 3.dp))
            Text(entry.symbolName, style = MaterialTheme.typography.titleMedium.copy(color = Color(0xFFE8F5F0)), modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (entry.before != null) {
                Text("− ${entry.before}", style = MaterialTheme.typography.bodyMedium.copy(color = IxelColors.CriticalRed, fontWeight = FontWeight.Normal), maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            if (entry.after != null) {
                Text("+ ${entry.after}", style = MaterialTheme.typography.bodyMedium.copy(color = IxelColors.IxelGreen, fontWeight = FontWeight.Normal), maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Text(entry.detail, style = MaterialTheme.typography.labelSmall.copy(color = IxelColors.TextMuted))
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Screen 5 — Symbol Detail
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun SymbolDetailScreen(
    projectId: String,
    symbolId: String,
    onBack: () -> Unit,
    viewModel: SymbolDetailViewModel = hiltViewModel()
) {
    LaunchedEffect(symbolId) { viewModel.load(projectId, symbolId) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Column(modifier = Modifier.fillMaxSize().background(IxelColors.ObsidianBlack)) {
        IxelTopBar("Símbolo", onBack = onBack)

        when (val s = state) {
            is SymbolDetailUiState.Loading -> LoadingScreen()
            is SymbolDetailUiState.Error -> ErrorScreen(s.message) { viewModel.load(projectId, symbolId) }
            is SymbolDetailUiState.Success -> {
                LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item {
                        // Hero
                        Column(
                            modifier = Modifier.fillMaxWidth().background(IxelColors.DeepForest, RoundedCornerShape(10.dp)).border(1.dp, IxelColors.BorderSubtle, RoundedCornerShape(10.dp)).padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                NodeColorDot(s.symbol.kind, Modifier.size(10.dp))
                                Text(s.symbol.simpleName, style = MaterialTheme.typography.displayMedium.copy(color = IxelColors.IxelGreen))
                            }
                            Text(s.symbol.kind.name.lowercase().replace("_", " "), style = MaterialTheme.typography.labelMedium.copy(color = IxelColors.TextDim, letterSpacing = 0.2.sp))
                            Text(s.symbol.qualifiedName, style = MaterialTheme.typography.labelSmall.copy(color = IxelColors.TextMuted))
                            if (s.symbol.signature != null) {
                                Text(s.symbol.signature, style = MaterialTheme.typography.bodyMedium.copy(color = IxelColors.TextDim))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (s.symbol.isAbstract) StatChip("abstract", IxelColors.WarningCopperDim, IxelColors.WarningCopper)
                                if (s.symbol.isOverride) StatChip("override", IxelColors.WarningCopperDim, IxelColors.WarningCopper)
                                StatChip(s.symbol.visibility.name.lowercase(), IxelColors.IxelGreenDim, IxelColors.IxelGreen)
                            }
                        }
                    }

                    if (s.issues.isNotEmpty()) {
                        item {
                            Text("Issues", style = MaterialTheme.typography.labelMedium.copy(color = IxelColors.TextDim, letterSpacing = 0.15.sp))
                        }
                        items(s.issues) { issue -> IssueCard(issue) }
                    }

                    if (s.referencedBy.isNotEmpty()) {
                        item { Text("Referenciado por", style = MaterialTheme.typography.labelMedium.copy(color = IxelColors.TextDim, letterSpacing = 0.15.sp)) }
                        items(s.referencedBy) { sym -> SymbolRow(sym, onClick = {}) }
                    }

                    if (s.dependsOn.isNotEmpty()) {
                        item { Text("Depende de", style = MaterialTheme.typography.labelMedium.copy(color = IxelColors.TextDim, letterSpacing = 0.15.sp)) }
                        items(s.dependsOn) { sym -> SymbolRow(sym, onClick = {}) }
                    }
                }
            }
        }
    }
}
