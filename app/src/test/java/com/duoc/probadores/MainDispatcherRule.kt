package com.duoc.probadores

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.rules.TestWatcher
import org.junit.runner.Description

/**
 * Regla de JUnit que cambia el "hilo principal" de Android (Dispatchers.Main) por uno de prueba.
 * Los ViewModels usan viewModelScope, que lanza corrutinas en Dispatchers.Main; en un test del PC
 * no existe hilo principal de Android, así que se reemplaza. Con UnconfinedTestDispatcher las
 * corrutinas se ejecutan de inmediato, por lo que el test puede revisar el resultado enseguida.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule(
    private val dispatcher: TestDispatcher = UnconfinedTestDispatcher()
) : TestWatcher() {
    override fun starting(description: Description) = Dispatchers.setMain(dispatcher)
    override fun finished(description: Description) = Dispatchers.resetMain()
}
