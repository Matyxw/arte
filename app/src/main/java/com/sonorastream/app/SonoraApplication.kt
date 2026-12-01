package com.sonorastream.app

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

/**
 * Punto de entrada de la aplicación que inicializa el contenedor
 * raíz de dependencias de Dagger Hilt.
 */
@HiltAndroidApp
class SonoraApplication : Application()
