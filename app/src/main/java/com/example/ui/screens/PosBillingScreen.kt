package com.example.ui.screens

import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.Product
import com.example.data.model.UiState
import com.example.data.printer.EscPosReceiptFormatter
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.StockBadge
import com.example.ui.components.ThermalReceiptPreview
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.OrangeContainer
import com.example.ui.theme.SafetyOrange
import com.example.ui.theme.StockGoodGreen
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.example.ui.viewmodel.PosViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PosBillingScreen(
    viewModel: PosViewModel,
    onNavigateToSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val productsState by viewModel.productsState.collectAsStateWithLifecycle()
    val filteredProducts by viewModel.filteredProducts.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val cartState by viewModel.cartState.collectAsStateWithLifecycle()
    val printerState by viewModel.printerState.collectAsStateWithLifecycle()
    val completedInvoice by viewModel.lastCompletedInvoice.collectAsStateWithLifecycle()

    var showCartSheet by remember { mutableStateOf(false) }

    val printerLabel = if (printerState.config.hasPrinter) {
        "${printerState.config.selectedName} (${printerState.config.paperWidth.mm}mm)"
    } else {
        "Not configured (Settings)"
    }

    val cartQtyByProductId = remember(cartState.items) {
        cartState.items.associate { it.product.id to it.qty }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isExpandedPane = maxWidth >= 820.dp

        Row(modifier = Modifier.fillMaxSize()) {
            // LEFT / MAIN CATALOG PANE
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Header Strip
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.background)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column {
                                Text(
                                    text = stringResource(R.string.brand_company_name),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = SafetyOrange,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.6.sp,
                                    ),
                                )
                                Text(
                                    text = "POS Terminal",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = TextPrimary,
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (viewModel.isGuestMode) {
                                    Surface(
                                        color = OrangeContainer,
                                        shape = RoundedCornerShape(6.dp),
                                        border = BorderStroke(1.dp, SafetyOrange.copy(alpha = 0.6f)),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.guest_mode_badge),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.Bold,
                                            ),
                                            color = SafetyOrange,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                            maxLines = 1,
                                        )
                                    }
                                }
                                Surface(
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(6.dp),
                                    border = BorderStroke(1.dp, HairlineBorder),
                                ) {
                                    Text(
                                        text = printerState.config.branchName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }

                        // Search Bar
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = viewModel::updateSearchQuery,
                            placeholder = {
                                Text(
                                    text = stringResource(R.string.pos_search_hint),
                                    color = TextTertiary,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Search,
                                    contentDescription = "Search",
                                    tint = SafetyOrange,
                                    modifier = Modifier.size(20.dp),
                                )
                            },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { viewModel.updateSearchQuery("") }) {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = "Clear search",
                                            tint = TextSecondary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            shape = MaterialTheme.shapes.medium,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = SafetyOrange,
                                unfocusedBorderColor = HairlineBorder,
                                focusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                                cursorColor = SafetyOrange,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("product_search_input"),
                        )

                        // Category Filter Strip
                        if (categories.size > 1) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                categories.forEach { category ->
                                    val active = category == selectedCategory
                                    Surface(
                                        onClick = { viewModel.selectCategory(category) },
                                        color = if (active) OrangeContainer else MaterialTheme.colorScheme.surface,
                                        shape = RoundedCornerShape(6.dp),
                                        border = BorderStroke(
                                            1.dp,
                                            if (active) SafetyOrange else HairlineBorder,
                                        ),
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = category,
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                                ),
                                                color = if (active) SafetyOrange else TextSecondary,
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Body Content
                    when (val state = productsState) {
                        is UiState.Loading -> {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator(color = SafetyOrange)
                            }
                        }

                        is UiState.Error -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(16.dp),
                                contentAlignment = Alignment.TopCenter,
                            ) {
                                EmptyStatePanel(
                                    icon = Icons.Outlined.Inventory2,
                                    title = "Unable to Load Products",
                                    message = state.message,
                                )
                            }
                        }

                        is UiState.Success -> {
                            if (state.data.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(16.dp),
                                    contentAlignment = Alignment.TopCenter,
                                ) {
                                    EmptyStatePanel(
                                        icon = Icons.Outlined.Inventory2,
                                        title = stringResource(R.string.pos_empty_title),
                                        message = stringResource(R.string.pos_empty_message),
                                        actionLabel = stringResource(R.string.pos_open_settings),
                                        onAction = onNavigateToSettings,
                                    )
                                }
                            } else if (filteredProducts.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(16.dp),
                                    contentAlignment = Alignment.TopCenter,
                                ) {
                                    EmptyStatePanel(
                                        icon = Icons.Filled.Search,
                                        title = "No Matching Products",
                                        message = "Try a different product name, SKU, or category filter.",
                                    )
                                }
                            } else {
                                val bottomPadding = if (!isExpandedPane && cartState.items.isNotEmpty()) 96.dp else 16.dp
                                LazyVerticalGrid(
                                    columns = GridCells.Adaptive(minSize = 160.dp),
                                    contentPadding = PaddingValues(
                                        start = 16.dp,
                                        end = 16.dp,
                                        top = 4.dp,
                                        bottom = bottomPadding,
                                    ),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxSize(),
                                ) {
                                    items(filteredProducts, key = { it.id }) { product ->
                                        ProductCard(
                                            product = product,
                                            inCartQty = cartQtyByProductId[product.id] ?: 0,
                                            onTap = { viewModel.addToCart(product) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Sticky Bottom Cart Bar (Compact / Phone Layout)
                if (!isExpandedPane) {
                    androidx.compose.animation.AnimatedVisibility(
                        visible = cartState.items.isNotEmpty(),
                        enter = slideInVertically { it },
                        exit = slideOutVertically { it },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        Surface(
                            onClick = { showCartSheet = true },
                            color = SafetyOrange,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 58.dp)
                                .testTag("open_cart_bar"),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.18f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = "${cartState.totalQty}",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onPrimary,
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = stringResource(R.string.pos_view_cart),
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onPrimary,
                                        )
                                        Text(
                                            text = "${cartState.paymentMethod.label} • Tap to checkout",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f),
                                        )
                                    }
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = EscPosReceiptFormatter.formatCurrency(cartState.total),
                                        style = MaterialTheme.typography.titleLarge.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                        ),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                    )
                                    Icon(
                                        imageVector = Icons.Outlined.ShoppingCart,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // RIGHT CART SIDE PANE (Expanded / Tablet Layout)
            if (isExpandedPane) {
                VerticalDivider(color = HairlineBorder)
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .width(360.dp)
                        .fillMaxHeight(),
                ) {
                    CartPanel(
                        cartState = cartState,
                        printerLabel = printerLabel,
                        onUpdateQty = viewModel::updateCartItemQty,
                        onDiscountChange = viewModel::updateDiscountText,
                        onPaymentMethodSelect = viewModel::selectPaymentMethod,
                        onCustomerNameChange = viewModel::updateCustomerName,
                        onCustomerPhoneChange = viewModel::updateCustomerPhone,
                        onClearCart = viewModel::clearCart,
                        onCompleteSale = { viewModel.completeSaleAndPrint() },
                    )
                }
            }
        }
    }

    // Cart Bottom Sheet (Phone Layout)
    if (showCartSheet) {
        ModalBottomSheet(
            onDismissRequest = { showCartSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = TextPrimary,
        ) {
            CartPanel(
                cartState = cartState,
                printerLabel = printerLabel,
                onUpdateQty = viewModel::updateCartItemQty,
                onDiscountChange = viewModel::updateDiscountText,
                onPaymentMethodSelect = viewModel::selectPaymentMethod,
                onCustomerNameChange = viewModel::updateCustomerName,
                onCustomerPhoneChange = viewModel::updateCustomerPhone,
                onClearCart = {
                    viewModel.clearCart()
                    showCartSheet = false
                },
                onCompleteSale = {
                    viewModel.completeSaleAndPrint(onComplete = { showCartSheet = false })
                },
                modifier = Modifier.padding(bottom = 16.dp),
            )
        }
    }

    // Completed Invoice Receipt Preview Dialog
    val invoice = completedInvoice
    if (invoice != null) {
        AlertDialog(
            onDismissRequest = viewModel::dismissCompletedInvoice,
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = TextPrimary,
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CheckCircle,
                        contentDescription = null,
                        tint = StockGoodGreen,
                        modifier = Modifier.size(22.dp),
                    )
                    Text("Sale Completed", style = MaterialTheme.typography.titleLarge)
                }
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = if (viewModel.isGuestMode) {
                            "Invoice ${invoice.invoiceNo} saved locally (Guest Mode) and stock decremented."
                        } else {
                            "Invoice ${invoice.invoiceNo} saved to Firestore and stock decremented."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                    ThermalReceiptPreview(
                        invoice = invoice,
                        printerConfig = printerState.config,
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.reprintInvoice(invoice) },
                    enabled = !printerState.isPrinting,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SafetyOrange,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Outlined.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Print Again")
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = viewModel::dismissCompletedInvoice,
                    border = BorderStroke(1.dp, HairlineBorder),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Done", color = TextPrimary)
                }
            },
        )
    }
}

@Composable
private fun ProductCard(
    product: Product,
    inCartQty: Int,
    onTap: () -> Unit,
) {
    val isOut = product.stockQty <= 0
    val borderColor = when {
        inCartQty > 0 -> SafetyOrange
        isOut -> HairlineBorder.copy(alpha = 0.5f)
        else -> HairlineBorder
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(enabled = !isOut, onClick = onTap)
            .testTag("product_card_${product.sku.lowercase().replace('-', '_')}"),
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(if (inCartQty > 0) 1.5.dp else 1.dp, borderColor),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = product.sku.ifBlank { product.category.uppercase() },
                    style = MaterialTheme.typography.labelSmall,
                    color = TextTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (inCartQty > 0) {
                    Box(
                        modifier = Modifier
                            .background(SafetyOrange, RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = "×$inCartQty",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = product.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isOut) TextTertiary else TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.heightIn(min = 40.dp),
                )
                Text(
                    text = "${product.variant} • ${product.category}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            StockBadge(stockQty = product.stockQty)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = EscPosReceiptFormatter.formatCurrency(product.unitPrice),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = if (isOut) ErrorRed else SafetyOrange,
                )
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (isOut) MaterialTheme.colorScheme.surfaceVariant else OrangeContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.AddShoppingCart,
                        contentDescription = "Add ${product.name} to cart",
                        tint = if (isOut) TextTertiary else SafetyOrange,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}
