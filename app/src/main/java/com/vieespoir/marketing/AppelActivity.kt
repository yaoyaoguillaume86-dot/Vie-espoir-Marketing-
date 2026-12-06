package com.vieespoir.marketing

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.firebase.auth.FirebaseAuth
import io.livekit.android.ConnectOptions
import io.livekit.android.LiveKit
import io.livekit.android.room.Room
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Ecran de test des appels VIE ESPOIR MARKETING.
 * Les deux membres doivent saisir exactement le même nom de salon.
 */
class AppelActivity : Activity() {

    private val endpoint = "https://vie-espoir-livekit.yaoyaoguillaume86.workers.dev/"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var room: Room? = null
    private var appelVideo = false
    private lateinit var statut: TextView
    private lateinit var nomSalon: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(28, 24, 28, 24)
        }

        val titre = TextView(this).apply {
            text = "📞 APPELS VIE ESPOIR"
            textSize = 23f
            gravity = Gravity.CENTER
            setTextColor(android.graphics.Color.rgb(8, 85, 40))
        }
        layout.addView(titre)

        val explication = TextView(this).apply {
            text = "Pour tester un appel, les deux membres doivent être connectés à leur compte et saisir le même nom de salon."
            textSize = 15f
            gravity = Gravity.CENTER
            setPadding(0, 18, 0, 18)
        }
        layout.addView(explication)

        nomSalon = EditText(this).apply {
            hint = "Nom du salon (ex. reunion-001)"
            setSingleLine(true)
        }
        layout.addView(nomSalon)

        val audio = Button(this).apply {
            text = "📞 Démarrer un appel audio"
            setOnClickListener { verifierEtDemarrer(false) }
        }
        layout.addView(audio)

        val video = Button(this).apply {
            text = "🎥 Démarrer un appel vidéo"
            setOnClickListener { verifierEtDemarrer(true) }
        }
        layout.addView(video)

        val terminer = Button(this).apply {
            text = "🔴 Terminer l'appel"
            setOnClickListener { terminerAppel() }
        }
        layout.addView(terminer)

        statut = TextView(this).apply {
            text = "En attente"
            textSize = 15f
            gravity = Gravity.CENTER
            setPadding(0, 20, 0, 0)
        }
        layout.addView(statut)

        val retour = Button(this).apply {
            text = "⬅ Retour à la boutique"
            setOnClickListener { finish() }
        }
        layout.addView(retour)

        setContentView(layout)
    }

    private fun verifierEtDemarrer(video: Boolean) {
        val salon = nomSalon.text.toString().trim()
        if (salon.isBlank()) {
            statut.text = "Saisissez un nom de salon."
            return
        }
        if (FirebaseAuth.getInstance().currentUser == null) {
            statut.text = "Connectez-vous à votre compte avant d'appeler."
            return
        }
        appelVideo = video
        val permissions = if (video) {
            arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA)
        } else {
            arrayOf(Manifest.permission.RECORD_AUDIO)
        }
        val manquantes = permissions.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (manquantes.isNotEmpty()) {
            ActivityCompat.requestPermissions(this, manquantes.toTypedArray(), 710)
        } else {
            obtenirJetonEtConnecter(salon)
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<out String>, grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 710) {
            if (grantResults.isNotEmpty() && grantResults.all { it == PackageManager.PERMISSION_GRANTED }) {
                obtenirJetonEtConnecter(nomSalon.text.toString().trim())
            } else {
                statut.text = "Autorisez le micro et, pour la vidéo, la caméra."
            }
        }
    }

    private fun obtenirJetonEtConnecter(salon: String) {
        val utilisateur = FirebaseAuth.getInstance().currentUser ?: run {
            statut.text = "Session expirée. Reconnectez-vous."
            return
        }
        statut.text = "Préparation de l'appel..."
        utilisateur.getIdToken(false)
            .addOnSuccessListener { resultat ->
                val idToken = resultat.token
                if (idToken.isNullOrBlank()) {
                    statut.text = "Impossible de vérifier votre compte."
                    return@addOnSuccessListener
                }
                Thread {
                    try {
                        val connexion = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                            requestMethod = "POST"
                            connectTimeout = 15000
                            readTimeout = 20000
                            doOutput = true
                            setRequestProperty("Content-Type", "application/json")
                            setRequestProperty("Authorization", "Bearer $idToken")
                        }
                        connexion.outputStream.use {
                            it.write(JSONObject().put("room", salon).toString().toByteArray(Charsets.UTF_8))
                        }
                        val code = connexion.responseCode
                        val flux = if (code in 200..299) connexion.inputStream else connexion.errorStream
                        val reponse = flux.bufferedReader().use { it.readText() }
                        connexion.disconnect()
                        if (code !in 200..299) throw IllegalStateException("Erreur serveur ($code): $reponse")
                        val json = JSONObject(reponse)
                        val serveur = json.getString("serverUrl")
                        val jeton = json.getString("token")
                        runOnUiThread { connecterLiveKit(serveur, jeton) }
                    } catch (e: Exception) {
                        runOnUiThread { statut.text = "Échec : ${e.message ?: "connexion impossible"}" }
                    }
                }.start()
            }
            .addOnFailureListener {
                statut.text = "Vérification du compte impossible : ${it.message}"
            }
    }

    private fun connecterLiveKit(serveur: String, jeton: String) {
        try {
            statut.text = "Connexion au salon..."
            room = LiveKit.create(applicationContext)
            scope.launch {
                try {
                    room?.connect(
                        serveur,
                        jeton,
                        ConnectOptions(audio = true, video = appelVideo)
                    )
                    statut.text = if (appelVideo) {
                        "Connecté. Micro et caméra activés. Partagez le nom du salon avec l'autre membre."
                    } else {
                        "Connecté en audio. Partagez le nom du salon avec l'autre membre."
                    }
                } catch (e: Exception) {
                    statut.text = "Connexion LiveKit impossible : ${e.message}"
                    room?.release()
                    room = null
                }
            }
        } catch (e: Exception) {
            statut.text = "Erreur LiveKit : ${e.message}"
        }
    }

    private fun terminerAppel() {
        try {
            room?.release()
        } catch (_: Exception) { }
        room = null
        statut.text = "Appel terminé."
    }

    override fun onDestroy() {
        terminerAppel()
        super.onDestroy()
    }
}
