package io.github.kakocola.fotosnatv.celular

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat

/**
 * "Serviço em primeiro plano": a notificação fixa que avisa que o app está
 * ligado à TV. Sem ele, a MIUI fecharia o app assim que a tela do celular
 * apagasse, e a apresentação pararia.
 */
class ServicoTransmissao : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val gerenciador = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) {
            gerenciador.createNotificationChannel(
                NotificationChannel(CANAL, "Transmissão para a TV", NotificationManager.IMPORTANCE_LOW).apply {
                    description = "Aparece enquanto o celular está ligado à TV"
                    setShowBadge(false)
                },
            )
        }
        val abrir = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notificacao: Notification = NotificationCompat.Builder(this, CANAL)
            .setSmallIcon(R.drawable.ic_notificacao)
            .setContentTitle("Fotos na TV")
            .setContentText("Ligado à TV. Toque para abrir.")
            .setOngoing(true)
            .setContentIntent(abrir)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
        val tipo = if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE else 0
        try {
            ServiceCompat.startForeground(this, 1, notificacao, tipo)
        } catch (_: Exception) {
            stopSelf()
        }
        return START_NOT_STICKY
    }

    companion object {
        private const val CANAL = "transmissao"
    }
}
