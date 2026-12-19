package io.github.kakocola.fotosnatv.celular

import android.app.Application

class FotosApp : Application() {
    lateinit var controlador: Controlador
        private set

    override fun onCreate() {
        super.onCreate()
        controlador = Controlador(this)
    }
}
