package com.example.data

import com.example.data.firebase.PosRepository
import com.example.data.model.CartItem
import com.example.data.model.Invoice
import com.example.data.model.PaymentMethod
import com.example.data.model.Product
import kotlinx.coroutines.flow.Flow

interface PosDataSource {
    val isLocalGuest: Boolean
    fun observeProducts(): Flow<List<Product>>
    fun observeInvoices(): Flow<List<Invoice>>
    suspend fun completeSale(
        branchName: String,
        customerName: String,
        customerPhone: String,
        cartItems: List<CartItem>,
        discount: Double,
        paymentMethod: PaymentMethod,
    ): Result<Invoice>
    suspend fun seedSampleProducts(): Result<Int>
}

class FirestorePosDataSource(
    private val repository: PosRepository,
    private val userId: String,
) : PosDataSource {
    override val isLocalGuest: Boolean = false

    override fun observeProducts(): Flow<List<Product>> = repository.observeProducts(userId)

    override fun observeInvoices(): Flow<List<Invoice>> = repository.observeInvoices(userId)

    override suspend fun completeSale(
        branchName: String,
        customerName: String,
        customerPhone: String,
        cartItems: List<CartItem>,
        discount: Double,
        paymentMethod: PaymentMethod,
    ): Result<Invoice> = repository.completeSale(
        userId = userId,
        branchName = branchName,
        customerName = customerName,
        customerPhone = customerPhone,
        cartItems = cartItems,
        discount = discount,
        paymentMethod = paymentMethod,
    )

    override suspend fun seedSampleProducts(): Result<Int> = repository.seedSampleProducts(userId)
}
