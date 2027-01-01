
package com.vieespoir.marketing

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.ClipData
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.text.InputType
import android.text.TextUtils
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions

// ========================================================
// VIE ESPOIR MARKETING
// ECRAN DE BIENVENUE OFFICIEL AVEC LOGO LION
// VERIFICATION INTERNET + OUVERTURE AUTOMATIQUE
// ========================================================

class SplashActivity : android.app.Activity() {

    private val handler =
        android.os.Handler(android.os.Looper.getMainLooper())

    private var verificationEnCours = false
    private var ouvertureEnCours = false
    private var ecranDetruit = false

    private lateinit var message: android.widget.TextView
    private lateinit var boutonReessayer: android.widget.Button

    override fun onCreate(savedInstanceState: android.os.Bundle?) {
        super.onCreate(savedInstanceState)

        val fond = android.widget.FrameLayout(this).apply {
            background = android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
                intArrayOf(
                    android.graphics.Color.rgb(5, 12, 9),
                    android.graphics.Color.rgb(17, 43, 29),
                    android.graphics.Color.rgb(3, 8, 6)
                )
            )
        }

        // Logo officiel fourni : apparition progressive et agrandissement
        val presentation = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            gravity = android.view.Gravity.CENTER
        }

        val imageBienvenue = android.widget.ImageView(this).apply {
            setImageResource(R.drawable.logo_lion_dore)
            scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
            alpha = 0f
            scaleX = 0.18f
            scaleY = 0.18f
            contentDescription = "Logo officiel Vie Espoir Marketing"
        }

        presentation.addView(
            imageBienvenue,
            android.widget.LinearLayout.LayoutParams(dp(270), dp(270))
        )

        val sousTitre = android.widget.TextView(this).apply {
            text = "VOTRE BOUTIQUE EN LIGNE"
            textSize = 14f
            letterSpacing = 0.20f
            gravity = android.view.Gravity.CENTER
            setTextColor(android.graphics.Color.rgb(226, 190, 112))
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            alpha = 0f
            setPadding(0, dp(8), 0, 0)
        }
        presentation.addView(sousTitre)

        fond.addView(
            presentation,
            android.widget.FrameLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.WRAP_CONTENT,
                android.view.ViewGroup.LayoutParams.WRAP_CONTENT,
                android.view.Gravity.CENTER
            )
        )

        // Animation : le logo démarre petit puis prend sa taille normale
        imageBienvenue.animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(1800)
            .setInterpolator(android.view.animation.OvershootInterpolator(0.8f))
            .start()

        sousTitre.animate()
            .alpha(1f)
            .setStartDelay(900)
            .setDuration(1200)
            .start()

        // Zone de connexion en bas de l'écran
        val zoneConnexion = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            gravity = android.view.Gravity.CENTER
            setPadding(dp(16), dp(12), dp(16), dp(16))
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(android.graphics.Color.argb(225, 12, 25, 18))
                cornerRadius = dp(18).toFloat()
                setStroke(dp(1), android.graphics.Color.rgb(153, 119, 55))
            }
        }

        val chargement = android.widget.ProgressBar(this).apply {
            isIndeterminate = true
            indeterminateTintList =
                android.content.res.ColorStateList.valueOf(
                    android.graphics.Color.rgb(226, 190, 112)
                )
        }

        zoneConnexion.addView(
            chargement,
            android.widget.LinearLayout.LayoutParams(dp(32), dp(32))
        )

        message = android.widget.TextView(this).apply {
            text = "Préparation de votre boutique..."
            textSize = 14f
            gravity = android.view.Gravity.CENTER
            setTextColor(android.graphics.Color.WHITE)
            setPadding(0, dp(10), 0, dp(8))
        }
        zoneConnexion.addView(message)

        boutonReessayer = android.widget.Button(this).apply {
            text = "Réessayer"
            visibility = android.view.View.GONE
            setTextColor(android.graphics.Color.rgb(20, 29, 23))
            backgroundTintList =
                android.content.res.ColorStateList.valueOf(
                    android.graphics.Color.rgb(226, 190, 112)
                )
            setOnClickListener {
                visibility = android.view.View.GONE
                message.text = "Vérification de la connexion Internet..."
                verifierInternet()
            }
        }
        zoneConnexion.addView(boutonReessayer)

        fond.addView(
            zoneConnexion,
            android.widget.FrameLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.ViewGroup.LayoutParams.WRAP_CONTENT,
                android.view.Gravity.BOTTOM
            ).apply {
                setMargins(dp(18), 0, dp(18), dp(24))
            }
        )

        setContentView(fond)

        // Laisse le temps à l'animation de se terminer avant la vérification
        handler.postDelayed({
            if (!ecranDetruit) verifierInternet()
        }, 10000)
    }

    private fun dp(valeur: Int): Int {
        return (valeur * resources.displayMetrics.density).toInt()
    }

    private fun verifierInternet() {
        if (verificationEnCours || ouvertureEnCours || ecranDetruit) return
        verificationEnCours = true

        Thread {
            val connecte = try {
                val gestionnaire =
                    getSystemService(CONNECTIVITY_SERVICE) as
                        android.net.ConnectivityManager
                val reseau = gestionnaire.activeNetwork
                val capacites = gestionnaire.getNetworkCapabilities(reseau)
                capacites != null &&
                    capacites.hasCapability(
                        android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET
                    ) &&
                    capacites.hasCapability(
                        android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED
                    )
            } catch (_: Exception) {
                false
            }

            runOnUiThread {
                if (ecranDetruit || isFinishing) return@runOnUiThread
                verificationEnCours = false

                if (connecte) {
                    if (ouvertureEnCours) return@runOnUiThread
                    ouvertureEnCours = true
                    message.text = "Connexion réussie. Ouverture de la boutique..."
                    boutonReessayer.visibility = android.view.View.GONE

                    handler.postDelayed({
                        if (!ecranDetruit && !isFinishing) {
                            startActivity(
                                android.content.Intent(this, MainActivity::class.java)
                            )
                            finish()
                        }
                    }, 700)
                } else {
                    message.text =
                        "Pas de connexion Internet. Active Internet puis réessaie."
                    boutonReessayer.visibility = android.view.View.VISIBLE
                    handler.postDelayed({
                        if (!ecranDetruit && !ouvertureEnCours) verifierInternet()
                    }, 5000)
                }
            }
        }.start()
    }

    override fun onDestroy() {
        ecranDetruit = true
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }
}

// ============================================================
// APPLICATION PRINCIPALE
// ============================================================

class MainActivity : Activity() {
private val db = FirebaseFirestore.getInstance()
private val carrouselBanniereHandler = Handler(Looper.getMainLooper())
private var carrouselBanniereRunnable: Runnable? = null
// ========================================================  
// MODÈLES  
// ========================================================  


// ========================================================
// VIE ESPOIR MARKETING
// PRODUIT AVEC IDENTIFIANT UNIQUE DU VENDEUR
// ========================================================

data class Produit(
    val id: String = System.currentTimeMillis().toString(),

    var nom: String,
    var prix: String,
    var categorie: String,

    var stock: Int = 0,
    var description: String = "",

    // Plusieurs photos du produit
    var images: MutableList<String> = mutableListOf(),

    var vendeur: String = "",
    var entreprise: String = "",

    // Identifiant Firebase du propriétaire
    var vendeurId: String = "",

    // Visibilité du produit
    var actif: Boolean = true,

    // Adresse de la vidéo du produit
    var videoUrl: String = "",

    // Image miniature de la vidéo
    var videoMiniature: String = "",

    // Informations commerciales facultatives (compatibles avec les anciens produits)
    var prixPromotionnel: String = "",
    var marque: String = "",
    var reference: String = "",
    var variantes: String = "",
    var famille: String = ""
)


     class PanierItem(  
    val produitId: String,  
    val nom: String,  
    val prix: Int,  
    var quantite: Int,  
    val images: MutableList<String> = mutableListOf()  
)  

 

data class Commande(
    val id: String = "",
    val clientId: String = "",
    val client: String = "",
    val telephone: String = "",
    val adresse: String = "",
    val produit: String = "",
    val montant: String = "0",
    val paiement: String = "",
    var statut: String = "Nouvelle",
    val vendeurId: String = "",
    val dateCommande: Long = System.currentTimeMillis(),
    val livreurNom: String = "",
    val livreurTelephone: String = ""
)
// ========================================================
// ========================================================
// VIE ESPOIR MARKETING
//
// CLASSE COMPTE CLIENT ET VENDEUR
// PROFIL UTILISATEUR FIREBASE
// INFORMATIONS PERSONNELLES
//
// ========================================================
// =======================================================

data class Compte(
    val id: String,
    var nom: String,
    var entreprise: String,
    var email: String,
    var telephone: String,
    var adresse: String,
    var motDePasse: String,
    var type: String,
    var dateCreation: Long,
    var valide: Boolean = false,

    // =================================
    // ABONNEMENT VENDEUR
    // =================================

    var abonnementActif: Boolean = false,
    var dateDebutAbonnement: Long = 0L,
    var dateFinAbonnement: Long = 0L,
    var formuleAbonnement: Int = 0,
    // Adresse physique détaillée (distincte de l'adresse e-mail)
    var pays: String = "",
    var ville: String = "",
    var commune: String = "",
    var quartier: String = "",
    var adressePrecise: String = ""
)

// ========================================================  
// DONNÉES  
// ========================================================  

private val produits = ArrayList<Produit>()  
private val panier = ArrayList<PanierItem>()  
private val commandes = ArrayList<Commande>()  
private val comptes = ArrayList<Compte>()  
private val evenementsAdmin = ArrayList<String>()  

private var compteConnecteId = ""
private var imageProduit = ""
private val imagesProduit = ArrayList<String>()
private var videoProduit = ""
private var videoMiniatureProduit = ""
  
private val VIDEO_CAMERA_REQUEST = 103
private val VIDEO_GALLERY_REQUEST = 104
private val LIVRET_LIVREUR_REQUEST = 105
private var photoProfilLivreurChemin = ""
private lateinit var zoneProduits: LinearLayout
private lateinit var galeriePhotos: LinearLayout
private var mediaStatusView: TextView? = null
// ========================================================  
// HISTORIQUE DES ÉCRANS  
// ========================================================  

/*  
 * IMPORTANT :  
 * Chaque fois qu'un nouvel écran est affiché avec  
 * setContentView(), il est ajouté à l'historique.  
 *  
 * Ainsi le bouton RETOUR du téléphone permet de revenir  
 * progressivement aux écrans précédents.  
 */  

private val historiqueEcrans = ArrayList<View>()

private var restaurationEcran = false
private var remplacerEcranActuelAuProchainAffichage = false

// Après une sauvegarde réussie, remplacer la page courante dans l'historique.
override fun setContentView(view: View) {
    if (!restaurationEcran) {
        // Toute nouvelle page affichée n'est plus l'accueil ni le tableau de bord d'un espace.
        accueilPrincipalVisible = false
        pagePrincipaleEspaceVisible = false
        if (remplacerEcranActuelAuProchainAffichage) {
            if (historiqueEcrans.isNotEmpty()) historiqueEcrans.removeAt(historiqueEcrans.lastIndex)
            remplacerEcranActuelAuProchainAffichage = false
        }
        if (historiqueEcrans.lastOrNull() !== view) historiqueEcrans.add(view)
    }
    super.setContentView(view)
}

private fun afficherEnRemplacantEcran(action: () -> Unit) {
    remplacerEcranActuelAuProchainAffichage = true
    try { action() } finally { remplacerEcranActuelAuProchainAffichage = false }
}

private fun afficherEcranPrecedent(): Boolean {
    if (historiqueEcrans.size <= 1) return false

    // Retirer l'écran actuel, puis restaurer le précédent.
    historiqueEcrans.removeAt(historiqueEcrans.lastIndex)
    val precedent = historiqueEcrans.lastOrNull() ?: return false

    restaurationEcran = true
    try {
        super.setContentView(precedent)
    } finally {
        restaurationEcran = false
    }
    return true
}

private fun viderHistoriqueEtAfficher(view: View) {
    // Conserver l'écran précédent pour le bouton Retour Android.
    if (historiqueEcrans.lastOrNull() !== view) historiqueEcrans.add(view)
    restaurationEcran = true
    try { super.setContentView(view) } finally { restaurationEcran = false }
}

private fun reinitialiserHistoriqueEtAfficher(view: View) {
    historiqueEcrans.clear()
    historiqueEcrans.add(view)
    restaurationEcran = true
    try { super.setContentView(view) } finally { restaurationEcran = false }
}  

private var dernierAppuiRetour = 0L
private var accueilPrincipalVisible = false
private var espaceNavigationActuel: String? = null
private var pagePrincipaleEspaceVisible = false

private fun marquerPagePrincipaleEspace(type: String) {
    espaceNavigationActuel = type
    pagePrincipaleEspaceVisible = true
}

override fun onBackPressed() {
    // Ne pas réinitialiser dernierAppuiRetour ici : il doit conserver
    // l'heure du premier appui pour détecter le deuxième appui sous 2 secondes.

    // Depuis une sous-page, revenir au tableau de bord du même espace.
    if (espaceNavigationActuel != null && !pagePrincipaleEspaceVisible) {
        when (espaceNavigationActuel) {
            "VENDEUR" -> afficherEspaceVendeur()
            "LIVREUR" -> afficherEspaceLivreur()
            "ADMIN" -> afficherAdministration()
            else -> afficherAccueil()
        }
        return
    }

    // Depuis le tableau de bord vendeur, livreur ou administrateur,
    // revenir à l'accueil public avec les produits.
    if (espaceNavigationActuel != null && pagePrincipaleEspaceVisible) {
        afficherAccueil()
        return
    }

    // Depuis toute autre page, revenir à l'accueil public.
    if (!accueilPrincipalVisible) {
        afficherAccueil()
        return
    }

    // À l'accueil principal : double appui pour quitter l'application.
    val maintenant = android.os.SystemClock.uptimeMillis()
    if (maintenant - dernierAppuiRetour < 2000) {
        finish()
    } else {
        dernierAppuiRetour = maintenant
        android.widget.Toast.makeText(
            this,
            "Appuyez encore une fois pour quitter",
            android.widget.Toast.LENGTH_SHORT
        ).show()
    }
}

// ========================================================  
// STOCKAGE  
// ========================================================  

private val PREFS = "vie_espoir_data"  

private val PRODUCTS_KEY = "products"  
private val CART_KEY = "cart"  
private val ORDERS_KEY = "orders"  
private val ACCOUNTS_KEY = "accounts"  
private val EVENTS_KEY = "events"  

private val CONNECTED_ACCOUNT = "connected_account"  

private val CAMERA_REQUEST = 100  
private val MULTI_GALLERY_REQUEST = 102  

// ========================================================  
// ADMINISTRATEUR  
// ========================================================  

private val ADMIN_EMAIL = "admin@vieespoir.com"  
private val ADMIN_PASSWORD = "VieEspoirAdmin2026"  

private var adminConnecte = false  

// ========================================================  
// CONTACT / PAIEMENT  
// ========================================================  

private val ORANGE_WAVE = "0710405688"  
private val MTN = "0546420566"  

// ========================================================  
// COULEURS  
// ========================================================  

private val VERT = Color.rgb(20, 100, 50)  
private val VERT_FONCE = Color.rgb(8, 65, 32)  
private val OR = Color.rgb(218, 165, 32)  
private val BLANC = Color.WHITE  
private val FOND = Color.rgb(247, 249, 246)  
private val GRIS = Color.rgb(235, 237, 235)  
private val TEXTE = Color.rgb(35, 35, 35)  

private val prefs by lazy {  
    getSharedPreferences(PREFS, MODE_PRIVATE)  
}  
// ========================================================
// PRODUIT PARTAGE EN ATTENTE
// VIE ESPOIR MARKETING
// ========================================================
private var produitIdEnAttente: String? = null
// ========================================================
// DEMARRAGE DE L'APPLICATION
// OUVERTURE DES LIENS PRODUITS
// VIE ESPOIR MARKETING
// ========================================================

override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    installerDiagnosticCrash()

    window.statusBarColor = VERT_FONCE
    window.navigationBarColor = Color.WHITE

    chargerDonnees()

    compteConnecteId =
        prefs.getString(
            CONNECTED_ACCOUNT,
            ""
        ) ?: ""

    // Recuperer l'identifiant du produit partage
    produitIdEnAttente =
        intent?.data
            ?.takeIf {
                it.scheme == "vieespoir" &&
                it.host == "produit"
            }
            ?.lastPathSegment

    // Toujours ouvrir la page d'accueil publique au démarrage.
    // Firebase Auth conserve la session : on recharge le profil en arrière-plan,
    // sans rediriger automatiquement vers l'espace administrateur/vendeur/livreur.
    val utilisateurFirebase = FirebaseAuth.getInstance().currentUser
    if (utilisateurFirebase != null) {
        compteConnecteId = utilisateurFirebase.uid
        adminConnecte = utilisateurFirebase.uid == "1kpZWN50IHhvz4y4OxS60MVjckx1"
    }
    val brouillonAjoutActif = prefs.getBoolean("brouillon_ajout_actif", false)
    if (brouillonAjoutActif) {
        afficherAjouterProduit(restaurerBrouillon = true)
    } else {
        afficherAccueil()
    }
    if (utilisateurFirebase != null) {
        restaurerSessionFirebase()
    }

    afficherDiagnosticCrashSiDisponible()
    chargerProduitsFirebase()
}

// ========================================================
// DIAGNOSTIC DES FERMETURES INATTENDUES
// Le rapport est conservé pour être consulté au prochain
// démarrage et identifier précisément la ligne en erreur.
// ========================================================


/**
 * Restaure la session Firebase déjà ouverte sans redemander les identifiants.
 * Une erreur réseau ne déconnecte jamais l'utilisateur : il peut réessayer.
 */
private fun restaurerSessionFirebase(apresChargement: (() -> Unit)? = null) {
    val utilisateur = FirebaseAuth.getInstance().currentUser
    if (utilisateur == null) {
        compteConnecteId = ""
        adminConnecte = false
        apresChargement?.invoke()
        return
    }

    val uid = utilisateur.uid
    val uidAdmin = "1kpZWN50IHhvz4y4OxS60MVjckx1"

    if (uid == uidAdmin) {
        compteConnecteId = uid
        adminConnecte = true
        prefs.edit().putString(CONNECTED_ACCOUNT, uid).apply()
        apresChargement?.invoke()
        return
    }

    db.collection("Comptes").document(uid).get()
        .addOnSuccessListener { document ->
            if (!document.exists()) {
                // Ne pas déconnecter Firebase si le profil Firestore est momentanément absent.
                compteConnecteId = uid
                prefs.edit().putString(CONNECTED_ACCOUNT, uid).apply()
                Log.w("SESSION", "Profil Firestore introuvable pour la session $uid")
                apresChargement?.invoke()
                return@addOnSuccessListener
            }

            val role = (
                document.getString("role")
                    ?: document.getString("type")
                    ?: ""
                ).trim().lowercase(Locale.ROOT)

            if (role !in listOf("client", "vendeur", "livreur")) {
                Log.w("SESSION", "Rôle non reconnu pour la session $uid")
                apresChargement?.invoke()
                return@addOnSuccessListener
            }

            compteConnecteId = uid
            adminConnecte = false
            prefs.edit().putString(CONNECTED_ACCOUNT, uid).apply()

            val compte = Compte(
                id = uid,
                nom = document.getString("nom") ?: "",
                entreprise = document.getString("entreprise") ?: "",
                email = document.getString("email") ?: utilisateur.email ?: "",
                telephone = document.getString("telephone") ?: "",
                adresse = document.getString("adresse") ?: "",
                motDePasse = "",
                type = role.uppercase(Locale.ROOT),
                dateCreation = document.getLong("dateCreation") ?: System.currentTimeMillis(),
                valide = document.getBoolean("valide") == true,
                abonnementActif = document.getBoolean("abonnementActif") == true,
                dateDebutAbonnement = document.getLong("dateDebutAbonnement") ?: 0L,
                dateFinAbonnement = document.getLong("dateFinAbonnement") ?: 0L,
                formuleAbonnement = (document.getLong("formuleAbonnement") ?: 0L).toInt(),
                pays = document.getString("pays") ?: "",
                ville = document.getString("ville") ?: "",
                commune = document.getString("commune") ?: "",
                quartier = document.getString("quartier") ?: "",
                adressePrecise = document.getString("adressePrecise") ?: ""
            )

            comptes.removeAll { it.id == uid }
            comptes.add(compte)

            // Important : le chargement du profil ne change jamais l'écran affiché.
            apresChargement?.invoke()
        }
        .addOnFailureListener { erreur ->
            Log.e("SESSION", "Restauration du profil impossible ; session conservée", erreur)
            // La session Firebase reste ouverte et l'accueil reste affiché.
            apresChargement?.invoke()
        }
}
private fun installerDiagnosticCrash() {
    val gestionnairePrecedent =
        Thread.getDefaultUncaughtExceptionHandler()

    Thread.setDefaultUncaughtExceptionHandler { thread, erreur ->
        try {
            val rapport = Log.getStackTraceString(erreur)
            getSharedPreferences("vie_espoir_diagnostic", MODE_PRIVATE)
                .edit()
                .putString("dernier_crash", rapport)
                .putLong("date_crash", System.currentTimeMillis())
                .commit()
        } catch (diagnosticErreur: Throwable) {
            Log.e("DIAGNOSTIC_CRASH", "Impossible de sauvegarder le rapport", diagnosticErreur)
        }

        if (gestionnairePrecedent != null) {
            gestionnairePrecedent.uncaughtException(thread, erreur)
        } else {
            kotlin.system.exitProcess(2)
        }
    }
}

private fun afficherDiagnosticCrashSiDisponible() {
    val diagnosticPrefs =
        getSharedPreferences("vie_espoir_diagnostic", MODE_PRIVATE)

    val rapport =
        diagnosticPrefs.getString("dernier_crash", null)
            ?: return

    val date =
        diagnosticPrefs.getLong("date_crash", 0L)

    val dateTexte =
        if (date > 0L) {
            android.text.format.DateFormat.format("dd/MM/yyyy HH:mm", date).toString()
        } else {
            "Date inconnue"
        }

    val message = TextView(this).apply {
        text = "Un plantage a été détecté le $dateTexte.\n\n$rapport"
        textSize = 12f
        setTextColor(Color.DKGRAY)
        setTextIsSelectable(true)
        setPadding(24, 16, 24, 16)
    }

    val conteneur = ScrollView(this).apply {
        addView(message)
    }

    android.app.AlertDialog.Builder(this)
        .setTitle("Diagnostic du plantage — envoie cette capture")
        .setView(conteneur)
        .setPositiveButton("Fermer", null)
        .setNeutralButton("Effacer le rapport") { _, _ ->
            diagnosticPrefs.edit()
                .remove("dernier_crash")
                .remove("date_crash")
                .apply()
        }
        .show()
}

// ========================================================  
// INTERFACE DE BASE  
// ========================================================  

private fun layoutBase(): LinearLayout {  
    return LinearLayout(this).apply {  
        orientation = LinearLayout.VERTICAL  
        setPadding(12, 8, 12, 25)  
        setBackgroundColor(FOND)  
    }  
}  

private fun scroll(  
    contenu: LinearLayout  
): ScrollView {  
    return ScrollView(this).apply {  
        isFillViewport = true  
        addView(contenu)  
    }  
}  

private fun titre(  
    texte: String  
): TextView {  
    return TextView(this).apply {  
        text = texte  
        textSize = 21f  
        gravity = Gravity.CENTER  
        setTextColor(VERT)  
        typeface = Typeface.DEFAULT_BOLD  
        setPadding(8, 18, 8, 18)  
    }  
}  

private fun texte(  
    contenu: String,  
    taille: Float = 16f,  
    couleur: Int = TEXTE  
): TextView {  
    return TextView(this).apply {  
        text = contenu  
        textSize = taille  
        setTextColor(couleur)  
        setPadding(8, 7, 8, 7)  
    }  
}  

private fun bouton(  
    texte: String,  
    action: () -> Unit  
): Button {  

    return Button(this).apply {

        text = texte

        // Les boutons Retour restent visibles : ils permettent
        // de naviguer dans l'application sans dépendre du bouton Android.

        textSize = 14f
        setTextColor(TEXTE)  
        setBackgroundColor(GRIS)  
        typeface = Typeface.DEFAULT_BOLD  

        setOnClickListener {  
            action()  
        }  

        layoutParams =  
            LinearLayout.LayoutParams(  
                ViewGroup.LayoutParams.MATCH_PARENT,  
                ViewGroup.LayoutParams.WRAP_CONTENT  
            ).apply {  
                setMargins(4, 5, 4, 5)  
            }  
    }  
}  

private fun boutonVert(  
    texte: String,  
    action: () -> Unit  
): Button {  

    return Button(this).apply {

        text = texte

        // Même comportement pour les boutons verts : ne jamais
        // masquer une action de retour ou de navigation.

        textSize = 14f
        setTextColor(Color.WHITE)  
        setBackgroundColor(VERT)  
        typeface = Typeface.DEFAULT_BOLD  

        setOnClickListener {  
            action()  
        }  

        layoutParams =  
            LinearLayout.LayoutParams(  
                ViewGroup.LayoutParams.MATCH_PARENT,  
                ViewGroup.LayoutParams.WRAP_CONTENT  
            ).apply {  
                setMargins(4, 5, 4, 5)  
            }  
    }  
}  

private fun toast(  
    message: String  
) {  
    Toast.makeText(  
        this,  
        message,  
        Toast.LENGTH_SHORT  
    ).show()  
}  


 // ========================================================
 // VIE ESPOIR MARKETING
 // SYSTEME PHOTO ET VIDEO
 // ========================================================

 // 1. PRENDRE UNE PHOTO
 private fun prendrePhotoProduit() {
     val intention = Intent(MediaStore.ACTION_IMAGE_CAPTURE)

     if (intention.resolveActivity(packageManager) != null) {
         startActivityForResult(intention, CAMERA_REQUEST)
     } else {
         toast("Caméra photo indisponible")
     }
 }

 // 2. CHOISIR PLUSIEURS PHOTOS
 private fun choisirPhotosProduit() {
     val intention = Intent(Intent.ACTION_GET_CONTENT).apply {
         type = "image/*"
         putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
     }

     startActivityForResult(
         Intent.createChooser(intention, "Choisir les photos"),
         MULTI_GALLERY_REQUEST
     )
 }

 // 3. CHOISIR UNE VIDEO
 private fun choisirVideoProduit() {
     val intention = Intent(Intent.ACTION_GET_CONTENT).apply {
         type = "video/*"
     }

     startActivityForResult(
         Intent.createChooser(intention, "Choisir une vidéo"),
         VIDEO_GALLERY_REQUEST
     )
 }

 // 4. FILMER UN PRODUIT
 private fun filmerProduit() {
     val intention = Intent(MediaStore.ACTION_VIDEO_CAPTURE)

     if (intention.resolveActivity(packageManager) != null) {
         startActivityForResult(intention, VIDEO_CAMERA_REQUEST)
     } else {
         toast("Caméra vidéo indisponible")
     }
 }

 // 5. COPIER LES FICHIERS
 private fun copierUriVersFichier(
     uri: Uri,
     type: String
 ): String {
     return try {
         val extension = if (type == "video") ".mp4" else ".jpg"

         val fichier = File(
             cacheDir,
             "${type}_${System.currentTimeMillis()}$extension"
         )

         contentResolver.openInputStream(uri)?.use { entree ->
             fichier.outputStream().use { sortie ->
                 entree.copyTo(sortie)
             }
         } ?: return ""

         fichier.absolutePath

     } catch (e: Exception) {
         Log.e("MEDIA_PRODUIT", "Erreur de copie", e)
         toast("Erreur de récupération du fichier")
         ""
     }
 }

 // Crée une image fixe à partir de la première image de la vidéo.
 private fun extraireMiniatureVideo(cheminVideo: String): String {
     if (cheminVideo.isBlank()) return ""
     return try {
         val retriever = android.media.MediaMetadataRetriever()
         try {
             retriever.setDataSource(cheminVideo)
             val bitmap = retriever.getFrameAtTime(
                 1_000_000L,
                 android.media.MediaMetadataRetriever.OPTION_CLOSEST_SYNC
             ) ?: retriever.getFrameAtTime(0L)
             if (bitmap == null) return ""
             val fichier = File(cacheDir, "miniature_video_${System.currentTimeMillis()}.jpg")
             FileOutputStream(fichier).use { sortie ->
                 bitmap.compress(Bitmap.CompressFormat.JPEG, 88, sortie)
             }
             bitmap.recycle()
             fichier.absolutePath
         } finally {
             retriever.release()
         }
     } catch (e: Exception) {
         Log.e("MINIATURE_VIDEO", "Impossible d'extraire l'image de la vidéo", e)
         ""
     }
 }

 // 6. RECUPERATION DES PHOTOS ET VIDEOS
 // ATTENTION : UN SEUL onActivityResult DANS LA CLASSE

 override fun onActivityResult(
     requestCode: Int,
     resultCode: Int,
     data: Intent?
 ) {
     super.onActivityResult(requestCode, resultCode, data)

     if (resultCode != RESULT_OK) return

     when (requestCode) {

         CAMERA_REQUEST -> {
             val bitmap = data?.extras?.get("data") as? Bitmap

             if (bitmap != null) {
                 try {
                     val fichier = File(
                         cacheDir,
                         "photo_${System.currentTimeMillis()}.jpg"
                     )

                     FileOutputStream(fichier).use {
                         bitmap.compress(
                             Bitmap.CompressFormat.JPEG,
                             90,
                             it
                         )
                     }

                     imagesProduit.add(fichier.absolutePath)
                     imageProduit = fichier.absolutePath
                     if (::galeriePhotos.isInitialized) ajouterImageProduit(fichier.absolutePath)
                     mettreAJourStatutMedias()
                     toast("Photo ajoutée avec succès")

                 } catch (e: Exception) {
                     Log.e("MEDIA_PRODUIT", "Erreur photo", e)
                     toast("Erreur de sauvegarde de la photo")
                 }
             }
         }

         MULTI_GALLERY_REQUEST -> {
             val clip = data?.clipData

             if (clip != null) {
                 for (i in 0 until clip.itemCount) {
                     val chemin = copierUriVersFichier(
                         clip.getItemAt(i).uri,
                         "photo"
                     )

                     if (chemin.isNotBlank()) {
                         ajouterImageProduit(chemin)
                         imageProduit = chemin
                     }
                 }
             } else {
                 data?.data?.let { uri ->
                     val chemin = copierUriVersFichier(uri, "photo")

                     if (chemin.isNotBlank()) {
                         ajouterImageProduit(chemin)
                         imageProduit = chemin
                     }
                 }
             }

             mettreAJourStatutMedias()
             toast("${imagesProduit.size} photo(s) sélectionnée(s)")
         }

         VIDEO_CAMERA_REQUEST -> {
             val uri = data?.data

             if (uri != null) {
                 videoProduit = copierUriVersFichier(uri, "video")
                 videoMiniatureProduit = extraireMiniatureVideo(videoProduit)
                 mettreAJourStatutMedias()
                 toast("Vidéo enregistrée avec son aperçu")
             } else {
                 toast("Aucune vidéo récupérée")
             }
         }

         VIDEO_GALLERY_REQUEST -> {
             val uri = data?.data

             if (uri != null) {
                 videoProduit = copierUriVersFichier(uri, "video")
                 videoMiniatureProduit = extraireMiniatureVideo(videoProduit)
                 mettreAJourStatutMedias()
                 toast("Vidéo sélectionnée avec son aperçu")
             }
         }

         LIVRET_LIVREUR_REQUEST -> {
             val uri = data?.data
             if (uri != null) {
                 photoProfilLivreurChemin = copierUriVersFichier(uri, "photo")
                 if (photoProfilLivreurChemin.isNotBlank()) {
                     toast("Photo de profil sélectionnée. Appuie sur Enregistrer.")
                     afficherProfilLivreur()
                 } else {
                     toast("Impossible de récupérer la photo.")
                 }
             }
         }
     }
 }

 
    
// ========================================================
// VIE ESPOIR MARKETING
// ACCUEIL PREMIUM STYLE JUMIA
// BANNIERES AUTOMATIQUES + CATEGORIES + PRODUITS
// ========================================================

private fun afficherAccueil() {

    // Une navigation volontaire vers l'accueil ferme le brouillon d'ajout.
    prefs.edit().remove("brouillon_ajout_actif").apply()

    val root = layoutBase()
    val densite = resources.displayMetrics.density
    fun dp(v: Int) = (v * densite).toInt()

    // Palette de la maquette : vert profond, vert vif, blanc et jaune.
    val vertFonce = Color.rgb(0, 76, 32)
    val vert = Color.rgb(0, 145, 48)
    val vertClair = Color.rgb(91, 190, 75)
    val jaune = Color.rgb(255, 215, 0)
    val gris = Color.rgb(105, 115, 108)
    val fond = Color.WHITE

    root.setPadding(dp(14), dp(12), dp(14), dp(18))
    root.setBackgroundColor(fond)

    // ========================================================
    // OUTIL : FOND ARRONDI
    // ========================================================

    fun fondArrondi(
        couleur: Int,
        rayon: Int = 14,
        bordure: Int = 0
    ): android.graphics.drawable.GradientDrawable {

        return android.graphics.drawable.GradientDrawable().apply {
            setColor(couleur)
            cornerRadius = dp(rayon).toFloat()

            if (bordure != 0) {
                setStroke(dp(1), bordure)
            }
        }
    }

    // ========================================================
    // 1. EN-TETE PROFESSIONNEL
    // ========================================================

    val header = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(14), dp(11), dp(14), dp(11))
        background = fondArrondi(Color.rgb(0, 76, 32), 0)
        elevation = dp(2).toFloat()
    }

    val logo = ImageView(this).apply {
        setImageResource(R.drawable.logo_lion_dore)
        scaleType = ImageView.ScaleType.FIT_CENTER
        setPadding(dp(5), dp(5), dp(5), dp(5))
        background = fondArrondi(Color.WHITE, 16)
        layoutParams = LinearLayout.LayoutParams(dp(58), dp(58))
    }

    val nom = TextView(this).apply {
        text = "VIE ESPOIR\nMARKETING"
        textSize = 20f
        setTextColor(Color.WHITE)
        typeface = Typeface.DEFAULT_BOLD
        gravity = Gravity.CENTER_VERTICAL

        layoutParams = LinearLayout.LayoutParams(
            0,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            1f
        ).apply {
            marginStart = dp(10)
        }
    }

    // Petit logo officiel à droite : le menu reste accessible en bas.
    val logoEnteteDroite = ImageView(this).apply {
        setImageResource(applicationInfo.icon)
        scaleType = ImageView.ScaleType.FIT_CENTER
        contentDescription = "Logo officiel Vie Espoir Marketing"
        setPadding(dp(3), dp(3), dp(3), dp(3))
        background = fondArrondi(Color.WHITE, 14)
        layoutParams = LinearLayout.LayoutParams(dp(58), dp(58)).apply {
            marginStart = dp(10)
        }
    }

    val menuEntete = TextView(this).apply {
        text = "☰"
        textSize = 26f
        gravity = Gravity.CENTER
        setTextColor(Color.WHITE)
        setOnClickListener { afficherMenu() }
        layoutParams = LinearLayout.LayoutParams(dp(34), dp(58))
    }
    nom.text = "VIE ESPOIR\nMARKETING"
    nom.textSize = 18f
    logo.layoutParams = LinearLayout.LayoutParams(dp(62), dp(62))
    logoEnteteDroite.visibility = View.GONE
    header.addView(menuEntete)
    header.addView(logo)
    header.addView(nom)
    header.addView(TextView(this).apply {
        text = "🔔"
        textSize = 21f
        gravity = Gravity.CENTER
        setTextColor(Color.WHITE)
        layoutParams = LinearLayout.LayoutParams(dp(32), dp(58))
    })
    header.addView(TextView(this).apply {
        text = "🛒"
        textSize = 21f
        gravity = Gravity.CENTER
        setTextColor(Color.WHITE)
        setOnClickListener { afficherPanier() }
        layoutParams = LinearLayout.LayoutParams(dp(34), dp(58))
    })

    root.addView(
        header,
        LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply {
            setMargins(-dp(14), -dp(12), -dp(14), 0)
        }
    )

    // ========================================================
    // 2. SLOGAN
    // ========================================================

    root.addView(texte("ENSEMBLE POUR UN MEILLEUR AVENIR", 13f, vert).apply {
        gravity = Gravity.CENTER
        typeface = Typeface.DEFAULT_BOLD
        setPadding(0, dp(7), 0, dp(7))
    })

    // ========================================================
    // Recherche compacte intégrée dans une seule ligne.
    val ligneRecherche = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(12), dp(3), dp(5), dp(3))
        background = fondArrondi(Color.WHITE, 28, Color.rgb(215, 225, 215))
    }
    val recherche = EditText(this).apply {
        hint = "Rechercher un produit, une marque..."
        textSize = 15f
        minHeight = dp(42)
        setSingleLine(true)
        setPadding(dp(8), 0, dp(4), 0)
        setTextColor(Color.DKGRAY)
        setHintTextColor(gris)
        background = android.graphics.drawable.ColorDrawable(Color.TRANSPARENT)
    }
    ligneRecherche.addView(recherche, LinearLayout.LayoutParams(0, dp(44), 1f))
    ligneRecherche.addView(TextView(this).apply {
        text = "📷"
        textSize = 27f
        gravity = Gravity.CENTER
        setTextColor(Color.WHITE)
        background = fondArrondi(vert, 24)
        setPadding(dp(12), 0, dp(12), 0)
        setOnClickListener { afficherProduits(recherche.text.toString().trim()) }
    }, LinearLayout.LayoutParams(dp(48), dp(40)))
    root.addView(ligneRecherche, LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, dp(50)
    ).apply { bottomMargin = dp(12) })

    // OUTIL : TITRE DE SECTION
    // ========================================================

    fun titreSection(titre: String, sousTitre: String = "") {

        val ligneTitre = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
            setPadding(dp(3), dp(18), dp(3), dp(5))
        }
        ligneTitre.addView(
            TextView(this).apply {
                text = titre
                textSize = 18f
                setTextColor(vertFonce)
                typeface = Typeface.DEFAULT_BOLD
                maxLines = 2
                ellipsize = android.text.TextUtils.TruncateAt.END
            },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        ligneTitre.addView(
            TextView(this).apply {
                text = "Tout voir  ➜"
                textSize = 15f
                setTextColor(vertFonce)
                typeface = Typeface.DEFAULT_BOLD
                gravity = android.view.Gravity.CENTER_VERTICAL
                setPadding(dp(6), 0, 0, 0)
            },
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
        root.addView(ligneTitre)

        if (sousTitre.isNotEmpty()) {
            root.addView(
                texte(sousTitre, 12f, gris).apply {
                    setPadding(dp(3), 0, 0, dp(10))
                }
            )
        }
    }

    // ========================================================
    // OUTIL : CARROUSEL HORIZONTAL DE PRODUITS
    // ========================================================

    fun ajouterRangeeProduits(liste: List<Produit>): LinearLayout {
        val grille = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(2), dp(2), dp(2), dp(4))
        }
        liste.chunked(2).forEach { paire ->
            val ligne = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.TOP
            }
            paire.forEach { produit ->
                val conteneur = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                }
                ligne.addView(
                    conteneur,
                    LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginStart = dp(3)
                        marginEnd = dp(3)
                        bottomMargin = dp(10)
                    }
                )
                ajouterCarteProduit(
                    parent = conteneur,
                    produit = produit,
                    compact = true,
                    afficherVideoCarte = false
                )
            }
            if (paire.size == 1) ligne.addView(Space(this), LinearLayout.LayoutParams(0, 1, 1f))
            grille.addView(ligne, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ))
        }
        return grille
    }

    // Défilement automatique façon boutique en ligne : l'utilisateur
    // peut aussi faire glisser la rangée avec son doigt.
    // Défilement automatique lent dans chaque groupe de produits.
    // Le mouvement se met en pause au toucher pour laisser lire les cartes.
    fun activerDefilementAutomatique(vue: android.widget.HorizontalScrollView) {
        val gestionnaire = android.os.Handler(android.os.Looper.getMainLooper())
        var enPause = false
        val animation = object : Runnable {
            override fun run() {
                if (!vue.isAttachedToWindow) return
                if (!enPause) {
                    val contenu = vue.getChildAt(0)
                    if (contenu != null) {
                        val limite = (contenu.width - vue.width).coerceAtLeast(0)
                        if (limite > dp(2)) {
                            if (vue.scrollX >= limite - dp(2)) {
                                vue.scrollTo(0, 0)
                            } else {
                                vue.scrollBy(dp(1).coerceAtLeast(1), 0)
                            }
                        }
                    }
                }
                gestionnaire.postDelayed(this, 45L)
            }
        }
        vue.setOnTouchListener { _, evenement ->
            when (evenement.actionMasked) {
                android.view.MotionEvent.ACTION_DOWN,
                android.view.MotionEvent.ACTION_MOVE -> enPause = true
                android.view.MotionEvent.ACTION_UP,
                android.view.MotionEvent.ACTION_CANCEL -> {
                    enPause = false
                }
            }
            false
        }
        vue.post { gestionnaire.postDelayed(animation, 1200L) }
    }

    // ========================================================
    // 4. BANNIERE DE MARQUE ET SERVICES
    // Structure reprise de la maquette approuvée.
    // ========================================================
    val produitsVisibles = produits.filter { it.actif }

    // Défilé publicitaire animé : le produit grandit, puis monte et laisse
    // entrer le suivant. Passage automatique et au toucher.
    val banniere = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(12), dp(12), dp(12), dp(12))
        background = fondArrondi(Color.rgb(0, 105, 38), 20)
        elevation = dp(2).toFloat()
        clipToOutline = true
        isClickable = true
    }

    val contenuProduitBanniere = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
    }
    val photoBanniere = ImageView(this).apply {
        layoutParams = LinearLayout.LayoutParams(dp(112), dp(124)).apply {
            marginEnd = dp(12)
        }
        scaleType = ImageView.ScaleType.CENTER_CROP
        setBackgroundColor(Color.WHITE)
        contentDescription = "Photo du produit mis en avant"
        background = fondArrondi(Color.WHITE, 14)
        clipToOutline = true
    }
    contenuProduitBanniere.addView(photoBanniere)

    val contenuBanniere = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_VERTICAL
    }
    val titreBanniere = texte("Découvrez nos nouveautés", 17f, Color.WHITE).apply {
        typeface = Typeface.DEFAULT_BOLD
        maxLines = 2
    }
    val sousTitreBanniere = texte("Les nouveautés de votre boutique", 12f, Color.WHITE).apply {
        maxLines = 2
    }
    val apercuGammes = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(0, dp(7), 0, 0)
    }
    contenuBanniere.addView(titreBanniere)
    contenuBanniere.addView(sousTitreBanniere)
    contenuBanniere.addView(apercuGammes)
    contenuProduitBanniere.addView(
        contenuBanniere,
        LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
    )
    banniere.addView(contenuProduitBanniere)

    val produitsBanniere = produitsVisibles.filter { produit ->
        produit.images.any { it.isNotBlank() }
    }

    carrouselBanniereRunnable?.let { carrouselBanniereHandler.removeCallbacks(it) }
    if (produitsBanniere.isNotEmpty()) {
        var indexProduitBanniere = 0
        var transitionEnCours = false

        fun chargerProduitBanniere(index: Int) {
            val produit = produitsBanniere[index % produitsBanniere.size]
            titreBanniere.text = produit.nom
            sousTitreBanniere.text = "Découvrez ce produit dans notre boutique."
            apercuGammes.removeAllViews()
            apercuGammes.addView(texte("Touchez pour découvrir  →", 12f, jaune).apply {
                typeface = Typeface.DEFAULT_BOLD
            })
            val photo = produit.images.firstOrNull { it.isNotBlank() }.orEmpty()
            if (photo.isNotBlank()) chargerImageProduit(photoBanniere, photo)
            banniere.contentDescription = "Produit présenté : " + produit.nom
        }

        fun entrerProduitBanniere() {
            contenuProduitBanniere.apply {
                alpha = 0f
                scaleX = 0.55f
                scaleY = 0.55f
                translationY = dp(42).toFloat()
                animate().alpha(1f).scaleX(1f).scaleY(1f)
                    .translationY(0f).setDuration(750L)
                    .setInterpolator(android.view.animation.DecelerateInterpolator())
                    .withEndAction { transitionEnCours = false }
                    .start()
            }
        }

        fun passerProduitSuivant() {
            if (produitsBanniere.size < 2 || transitionEnCours) return
            transitionEnCours = true
            carrouselBanniereRunnable?.let { carrouselBanniereHandler.removeCallbacks(it) }
            contenuProduitBanniere.animate().cancel()
            contenuProduitBanniere.animate()
                .alpha(0f).scaleX(0.72f).scaleY(0.72f)
                .translationY(-dp(58).toFloat())
                .setDuration(420L)
                .setInterpolator(android.view.animation.AccelerateInterpolator())
                .withEndAction {
                    indexProduitBanniere = (indexProduitBanniere + 1) % produitsBanniere.size
                    chargerProduitBanniere(indexProduitBanniere)
                    contenuProduitBanniere.translationY = dp(42).toFloat()
                    contenuProduitBanniere.scaleX = 0.55f
                    contenuProduitBanniere.scaleY = 0.55f
                    entrerProduitBanniere()
                }
                .start()
        }

        chargerProduitBanniere(indexProduitBanniere)
        contenuProduitBanniere.post { entrerProduitBanniere() }

        if (produitsBanniere.size > 1) {
            val runnable = object : Runnable {
                override fun run() {
                    if (isFinishing || isDestroyed) return
                    passerProduitSuivant()
                    carrouselBanniereHandler.postDelayed(this, 4800L)
                }
            }
            carrouselBanniereRunnable = runnable
            carrouselBanniereHandler.postDelayed(runnable, 4800L)
        }

        banniere.setOnClickListener {
            carrouselBanniereRunnable?.let { carrouselBanniereHandler.removeCallbacks(it) }
            passerProduitSuivant()
            carrouselBanniereRunnable?.let {
                carrouselBanniereHandler.postDelayed(it, 4800L)
            }
        }
    } else {
        photoBanniere.setImageResource(android.R.drawable.ic_menu_gallery)
        titreBanniere.text = "Découvrez nos nouveautés"
        sousTitreBanniere.text = "Les nouveaux produits apparaîtront ici."
        apercuGammes.addView(texte("VIE ESPOIR MARKETING", 12f, jaune).apply {
            typeface = Typeface.DEFAULT_BOLD
        })
        banniere.setOnClickListener { afficherProduits("") }
    }

    root.addView(banniere, LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, dp(158)
    ).apply { topMargin = dp(8); bottomMargin = dp(10) })

    val services = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER
        setPadding(0, dp(7), 0, dp(7))
    }
    listOf("🚚\nLivraison rapide", "🛡️\nPaiement sécurisé", "↩\nRetour facile", "🎧\nAide 24h/7").forEach { libelle ->
        services.addView(texte(libelle, 8.5f, vertFonce).apply {
            gravity = Gravity.CENTER
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(3), dp(7), dp(3), dp(7))
            background = fondArrondi(Color.rgb(241, 249, 242), 12)
        }, LinearLayout.LayoutParams(0, dp(56), 1f).apply {
            marginEnd = dp(4)
        })
    }
    root.addView(services)

    // ========================================================
    // 5. CATEGORIES EN PETITES TUILES HORIZONTALES
    // ========================================================
    fun ajouterTitreAccueil(icone: String, libelle: String, action: () -> Unit) {
        val ligne = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2), dp(15), dp(2), dp(8))
        }
        ligne.addView(texte("$icone  $libelle", 18f, Color.BLACK).apply {
            typeface = Typeface.DEFAULT_BOLD
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        ligne.addView(texte("Tout voir ➜", 13f, vertFonce).apply {
            typeface = Typeface.DEFAULT_BOLD
            setOnClickListener { action() }
        })
        root.addView(ligne)
    }

    ajouterTitreAccueil("▱", "Nos Catégories") { afficherProduits("") }
    val categoriesAccueil = listOf(
        "Santé & Bien-être" to "🌿",
        "Cosmétiques & Soins" to "🧴",
        "Alimentation & Nutrition" to "🥗",
        "Parfums" to "🌸",
        "Savons" to "🧼",
        "Autres" to "•••"
    )
    val rangeeCategories = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
    categoriesAccueil.forEach { (nomCategorie, icone) ->
        val tuile = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(4), dp(8), dp(4), dp(8))
            background = fondArrondi(Color.WHITE, 13, Color.rgb(235, 238, 235))
            elevation = dp(1).toFloat()
            setOnClickListener { afficherProduits(nomCategorie) }
        }
        tuile.addView(texte(icone, 24f, vertFonce).apply { gravity = Gravity.CENTER })
        tuile.addView(texte(nomCategorie, 9f, Color.BLACK).apply {
            gravity = Gravity.CENTER
            typeface = Typeface.DEFAULT_BOLD
            maxLines = 2
        })
        rangeeCategories.addView(tuile, LinearLayout.LayoutParams(dp(78), dp(88)).apply {
            marginEnd = dp(6)
        })
    }
    root.addView(HorizontalScrollView(this).apply {
        isHorizontalScrollBarEnabled = false
        clipToPadding = false
        addView(rangeeCategories)
    }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(88)))

    // ========================================================
    // 6. PRODUITS VEDETTES : CARTES COMPACTES ET LISIBLES
    // ========================================================
    if (produitsVisibles.isNotEmpty()) {
        ajouterTitreAccueil("🔥", "Produits vedettes") { afficherProduits("") }
        // Présenter plusieurs familles/catégories sans écraser les cartes
        // sur la largeur d'un téléphone. Les produits défilent horizontalement.
        val groupesVedettes = produitsVisibles
            .groupBy { it.famille.trim().ifEmpty { it.categorie.trim().ifEmpty { "Autres" } } }
            .values
            .toList()
        val vedettes = (0 until 8)
            .flatMap { index -> groupesVedettes.mapNotNull { groupe -> groupe.getOrNull(index) } }
            .take(8)

        root.addView(
            ajouterRangeeProduits(vedettes),
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(8) }
        )
    }

    // ========================================================
    // 8. CATALOGUE : UNIQUEMENT LES PRODUITS ACTIFS
    // Les sections vides ne sont jamais affichées.
    // ========================================================

    if (produitsVisibles.isNotEmpty()) {

        // Chaque catégorie possède son propre groupe horizontal,
        // comme les rayons d'une grande boutique en ligne.
        produitsVisibles
            .groupBy { it.famille.trim().ifEmpty { it.categorie.trim().ifEmpty { "Autres" } } }
            .toSortedMap(String.CASE_INSENSITIVE_ORDER)
            .forEach { (categorie, articles) ->
                if (articles.isNotEmpty()) {
                    // Bandeau vert commun à toute la famille de produits.
                    val bandeauCategorie = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        setPadding(dp(14), dp(11), dp(14), dp(11))
                        background = fondArrondi(vertFonce, 13)
                        setOnClickListener { afficherProduits(categorie) }
                    }
                    bandeauCategorie.addView(TextView(this).apply {
                        text = "▦"
                        textSize = 21f
                        setTextColor(jaune)
                        gravity = Gravity.CENTER
                    }, LinearLayout.LayoutParams(dp(32), dp(34)))
                    bandeauCategorie.addView(TextView(this).apply {
                        text = "   ${categorie.uppercase()}   "
                        textSize = 15f
                        setTextColor(Color.WHITE)
                        typeface = Typeface.DEFAULT_BOLD
                        maxLines = 1
                        isSingleLine = true
                        ellipsize = android.text.TextUtils.TruncateAt.MARQUEE
                        marqueeRepeatLimit = -1
                        isSelected = true
                        isFocusable = true
                        isFocusableInTouchMode = true
                    }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                    bandeauCategorie.addView(TextView(this).apply {
                        text = "${articles.size} produit(s)  ›"
                        textSize = 11f
                        setTextColor(Color.rgb(225, 245, 229))
                    })
                    root.addView(bandeauCategorie, LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = dp(16); bottomMargin = dp(7) })
                    // Un seul grand cadre blanc rassemble tous les produits de cette famille.
                    val cadreProduitsGroupe = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        setPadding(dp(7), dp(8), dp(7), dp(8))
                        background = fondArrondi(Color.WHITE, 14)
                        elevation = dp(1).toFloat()
                    }
                    val rangeeCategorie = ajouterRangeeProduits(articles)
                    // Défilement manuel uniquement : l'utilisateur fait glisser les produits.
                    cadreProduitsGroupe.addView(
                        rangeeCategorie,
                        LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        )
                    )
                    root.addView(
                        cadreProduitsGroupe,
                        LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply { bottomMargin = dp(5) }
                    )
                }
            }


    } else {

        zoneProduits = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(18), dp(26), dp(18), dp(26))
            background = fondArrondi(Color.rgb(82, 8, 120), 18)
            addView(
                texte(
                    "🛍️ Votre boutique se prépare",
                    18f,
                    vertFonce
                ).apply {
                    gravity = Gravity.CENTER
                    typeface = Typeface.DEFAULT_BOLD
                }
            )
            addView(
                texte(
                    "Les produits disponibles apparaîtront ici automatiquement.",
                    13f,
                    gris
                ).apply {
                    gravity = Gravity.CENTER
                }
            )
        }
        root.addView(
            zoneProduits,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(18) }
        )
    }

    // ========================================================
    // 11. PIED DE PAGE
    // ========================================================

    val footer = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        setPadding(dp(12), dp(22), dp(12), dp(22))
        background = fondArrondi(Color.rgb(240, 249, 241), 15)
    }

    footer.addView(
        texte(
            "VIE ESPOIR MARKETING",
            17f,
            vertFonce
        ).apply {
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
        }
    )

    footer.addView(
        texte(
            "Ensemble pour un meilleur avenir",
            13f,
            jaune
        ).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(7), 0, dp(7))
        }
    )

    footer.addView(
        texte(
            "Produits • Commandes • Vente • Entreprises",
            12f,
            jaune
        ).apply {
            gravity = Gravity.CENTER
        }
    )

    root.addView(
        footer,
        LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply {
            topMargin = dp(20)
        }
    )

    // ========================================================
    // 12. NAVIGATION FIXE EN BAS
    // ========================================================

    val barreBas = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER
        setPadding(dp(4), dp(8), dp(4), dp(8))
        setBackgroundColor(Color.WHITE)
        elevation = dp(10).toFloat()
    }

    fun boutonNavigation(
        emoji: String,
        label: String,
        action: () -> Unit,
        actif: Boolean = false
    ) {

        val bloc = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(2), dp(4), dp(2), dp(4))

            setOnClickListener {
                action()
            }
        }

        bloc.addView(
            TextView(this).apply {
                text = emoji
                textSize = 23f
                gravity = Gravity.CENTER
                setTextColor(if (actif) vert else gris)
            }
        )

        bloc.addView(
            TextView(this).apply {
                text = label
                textSize = 11f
                gravity = Gravity.CENTER
                setTextColor(if (actif) vert else gris)
                typeface = if (actif) {
                    Typeface.DEFAULT_BOLD
                } else {
                    Typeface.DEFAULT
                }
            }
        )

        barreBas.addView(
            bloc,
            LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                1f
            )
        )
    }

    boutonNavigation("🏠", "Accueil", {
        afficherAccueil()
    }, true)

    boutonNavigation("▦", "Catégories", {
        afficherProduits("")
    })
    boutonNavigation("♡", "Favoris", {
        afficherProduits("")
    })
    boutonNavigation("🛒", "Panier", {
        afficherPanier()
    })
    boutonNavigation("👤", "Mon compte", {
        afficherCompte()
    })

    // ========================================================
    // 13. AFFICHAGE FINAL
    // ========================================================

    val ensemble = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setBackgroundColor(fond)
    }

    ensemble.addView(
        scroll(root),
        LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            0,
            1f
        )
    )

    ensemble.addView(
        barreBas,
        LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
    )

    reinitialiserHistoriqueEtAfficher(ensemble)
    accueilPrincipalVisible = true
    espaceNavigationActuel = null
    pagePrincipaleEspaceVisible = false
    dernierAppuiRetour = 0L

    // La bannière d'accueil est désormais statique.
    // Le défilement des rayons produits est géré séparément.
}

// ========================================================
// FIN ACCUEIL BOUTIQUE VERSION 1.5.0 - MAQUETTE VERTE
// VIE ESPOIR MARKETING
// ========================================================




// ========================================================  
// PRODUITS ACCUEIL  
//
// ========================================================
// CHARGEMENT AUTOMATIQUE DES PRODUITS FIREBASE
// VIE ESPOIR MARKETING
// ========================================================

private var ecouteurProduits: ListenerRegistration? = null

private fun chargerProduitsFirebase() {

    ecouteurProduits?.remove()
    ecouteurProduits = null

    android.util.Log.d(
        "FIREBASE_PRODUITS",
        "Démarrage de la synchronisation automatique"
    )

    ecouteurProduits = db.collection("Produits")
        .addSnapshotListener { result, erreur ->

            if (erreur != null) {

                android.util.Log.e(
                    "FIREBASE_PRODUITS",
                    "Erreur de synchronisation",
                    erreur
                )

                toast(
                    "Erreur Firebase : ${erreur.localizedMessage}"
                )

                return@addSnapshotListener
            }

            if (result == null) return@addSnapshotListener

            val produitsRecus = ArrayList<Produit>()

            for (document in result.documents) {

                val donnees = document.data ?: continue

                val nom = (
                    donnees["nom"]
                        ?: donnees["Nom"]
                        ?: donnees["name"]
                )?.toString()?.trim().orEmpty()

                if (nom.isEmpty()) continue

                val prixValeur =
                    donnees["prix"] ?: donnees["Prix"]

                val prix = when (prixValeur) {
                    is Number -> prixValeur.toInt().toString()
                    is String -> prixValeur
                    else -> "0"
                }

                val categorie = (
                    donnees["categorie"]
                        ?: donnees["category"]
                )?.toString() ?: "Autres produits"

                val stock = when (
                    val valeur = donnees["stock"]
                ) {
                    is Number -> valeur.toInt()
                    is String -> valeur.toIntOrNull() ?: 0
                    else -> 0
                }

                // PHOTOS : accepter les anciens et nouveaux noms de champs.
                // Ne jamais utiliser la miniature vidéo comme photo produit.
                val images = mutableListOf<String>()

                val imagesFirebase =
                    donnees["images"]
                        ?: donnees["photos"]
                        ?: donnees["imageUrls"]
                        ?: donnees["photoUrls"]

                if (imagesFirebase is List<*>) {
                    for (element in imagesFirebase) {
                        val url = when (element) {
                            is String -> element
                            is Map<*, *> -> (
                                element["url"]
                                    ?: element["downloadUrl"]
                                    ?: element["imageUrl"]
                                    ?: element["path"]
                                )?.toString().orEmpty()
                            else -> ""
                        }.trim()

                        if (url.isNotBlank() && !images.contains(url)) {
                            images.add(url)
                        }
                    }
                } else if (imagesFirebase is String && imagesFirebase.isNotBlank()) {
                    images.add(imagesFirebase.trim())
                }

                if (images.isEmpty()) {
                    val ancienneImage = (
                        donnees["image"]
                            ?: donnees["imageUrl"]
                            ?: donnees["photo"]
                            ?: donnees["urlImage"]
                    )?.toString()?.trim()

                    if (!ancienneImage.isNullOrBlank()) {
                        images.add(ancienneImage)
                    }
                }

                val description =
                    donnees["description"]?.toString() ?: ""

                val prixPromotionnel =
                    donnees["prixPromotionnel"]?.toString() ?: ""

                val marque =
                    donnees["marque"]?.toString() ?: ""

                val reference =
                    donnees["reference"]?.toString() ?: ""

                val variantes =
                    donnees["variantes"]?.toString() ?: ""

                val vendeur =
                    donnees["vendeur"]?.toString() ?: ""

                val entreprise =
                    donnees["entreprise"]?.toString() ?: ""

                // IDENTIFIANT DU VENDEUR
                val vendeurId =
                    donnees["vendeurId"]?.toString() ?: ""

                // VISIBILITÉ DU PRODUIT
                // Les anciens produits sans champ actif
                // restent visibles par défaut.
                val actif = when (val valeur = donnees["actif"]) {
                    is Boolean -> valeur
                    is String -> valeur.toBooleanStrictOrNull() ?: true
                    else -> true
                }

                val produit = Produit(
                    id = donnees["id"]?.toString()
                        ?.takeIf { it.isNotBlank() }
                        ?: document.id,

                    nom = nom,
                    prix = prix,
                    categorie = categorie,
                    famille = (donnees["famille"] ?: donnees["family"])?.toString()?.trim().orEmpty().ifEmpty { categorie },
                    stock = stock,
                    description = description,
                    images = images,
                    videoUrl = donnees["videoUrl"]?.toString() ?: "",
                    videoMiniature = donnees["videoMiniature"]?.toString() ?: "",
                    prixPromotionnel = prixPromotionnel,
                    marque = marque,
                    reference = reference,
                    variantes = variantes,
                    vendeur = vendeur,
                    entreprise = entreprise,
                    vendeurId = vendeurId,
                    actif = actif
                )

                produitsRecus.add(produit)
            }

            // ACTUALISER LES PRODUITS
            produits.clear()
            produits.addAll(produitsRecus)

            android.util.Log.d(
                "FIREBASE_PRODUITS",
                "Produits synchronisés : ${produits.size}"
            )

            // ACTUALISER TOUTE LA PAGE D'ACCUEIL DES QUE FIREBASE
            // FOURNIT LES PRODUITS : bandeau du haut, catégories,
            // sélection verte et liste des produits sont immédiatement remplis.
            if (
                ::zoneProduits.isInitialized &&
                zoneProduits.isAttachedToWindow
            ) {
                afficherAccueil()
            }

            // OUVRIR UN PRODUIT PARTAGÉ
            val idAouvrir = produitIdEnAttente

            if (!idAouvrir.isNullOrBlank()) {

                val produitTrouve = produits.find {
                    it.id == idAouvrir
                }

                if (produitTrouve != null) {

                    produitIdEnAttente = null

                    if (produitTrouve.actif) {
                        afficherDetailProduit(produitTrouve)
                    } else {
                        toast("Ce produit n'est plus disponible.")
                    }

                } else {

                    produitIdEnAttente = null

                    toast("Ce produit est introuvable.")
                }
            }
        }
}


override fun onDestroy() {
    arreterCarrouselAccueil()
    ecouteurProduits?.remove()
    ecouteurProduits = null
    super.onDestroy()
}
 // ========================================================
 // AFFICHER LES PRODUITS SUR L'ACCUEIL
 // Présentation en deux colonnes, style boutique en ligne
 // ========================================================


// ========================================================
// VIE ESPOIR MARKETING
// CARROUSEL AUTOMATIQUE - 3 SECONDES
// ========================================================

private val accueilCarrouselHandler =
    Handler(Looper.getMainLooper())

private var accueilCarrouselRunnable: Runnable? = null

private fun arreterCarrouselAccueil() {
    accueilCarrouselRunnable?.let {
        accueilCarrouselHandler.removeCallbacks(it)
    }
    accueilCarrouselRunnable = null
}

// ========================================================
// CARROUSEL HORIZONTAL DES PRODUITS
// ========================================================

private fun ajouterCarrouselAccueil(
    parent: LinearLayout,
    liste: List<Produit>
) {
    arreterCarrouselAccueil()
    if (liste.isEmpty()) return

    val densite = resources.displayMetrics.density
    fun dp(v: Int): Int = (v * densite).toInt()

    parent.addView(
        titre("✨ SÉLECTION VIE ESPOIR")
    )
    parent.addView(
        texte("Le meilleur de notre boutique. Découvrez nos produits en vedette.", 14f)
            .apply { setPadding(dp(3), 0, dp(3), dp(10)) }
    )

    val vitrine = android.widget.ViewFlipper(this).apply {
        flipInterval = 4_500
        isAutoStart = false
        inAnimation = android.view.animation.AnimationUtils.loadAnimation(
            this@MainActivity, android.R.anim.fade_in
        ).apply { duration = 650 }
        outAnimation = android.view.animation.AnimationUtils.loadAnimation(
            this@MainActivity, android.R.anim.fade_out
        ).apply { duration = 650 }
        setBackground(
            android.graphics.drawable.GradientDrawable().apply {
                setColor(Color.rgb(91, 10, 133))
                cornerRadius = dp(18).toFloat()
            }
        )
        setPadding(dp(8), dp(8), dp(8), dp(8))
        clipToPadding = true
        clipChildren = true
    }

    liste.forEach { produit ->
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(2), dp(2), dp(2), dp(4))
            setBackground(
                android.graphics.drawable.GradientDrawable().apply {
                    setColor(Color.WHITE)
                    cornerRadius = dp(15).toFloat()
                }
            )
        }
        ajouterCarteProduit(
            parent = page,
            produit = produit,
            compact = false,
            afficherVideoCarte = false
        )
        vitrine.addView(
            page,
            ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
    }

    parent.addView(
        vitrine,
        LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
    )

    if (liste.size > 1) {
        val indicateurs = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, dp(12))
        }
        val points = ArrayList<TextView>()
        repeat(liste.size) { index ->
            val point = texte("●", 11f).apply {
                setTextColor(if (index == 0) VERT else Color.LTGRAY)
                setPadding(dp(4), 0, dp(4), 0)
            }
            points.add(point)
            indicateurs.addView(point)
        }
        parent.addView(indicateurs)

        val actualiser = object : Runnable {
            override fun run() {
                if (!vitrine.isAttachedToWindow) return
                points.forEachIndexed { index, point ->
                    point.setTextColor(
                        if (index == vitrine.displayedChild) VERT
                        else Color.LTGRAY
                    )
                }
                accueilCarrouselHandler.postDelayed(this, 250L)
            }
        }
        accueilCarrouselRunnable = actualiser
        accueilCarrouselHandler.post(actualiser)

        vitrine.setOnClickListener {
            val produit = liste.getOrNull(vitrine.displayedChild)
            if (produit != null) afficherDetailProduit(produit)
        }
    }

    vitrine.post {
        if (vitrine.isAttachedToWindow && liste.size > 1) {
            vitrine.startFlipping()
        }
    }
}

// ========================================================
// VIE ESPOIR MARKETING
// AFFICHER LES PRODUITS SUR L'ACCUEIL
// STYLE JUMIA - DEUX COLONNES
// ========================================================

private fun afficherProduitsAccueil() {

    if (!::zoneProduits.isInitialized) return

    zoneProduits.removeAllViews()

    val densite = resources.displayMetrics.density

    fun dp(valeur: Int): Int =
        (valeur * densite).toInt()

    zoneProduits.setPadding(
        dp(10),
        dp(4),
        dp(10),
        dp(16)
    )

    zoneProduits.clipToPadding = false

    // ========================================================
    // 1. PRODUITS DISPONIBLES
    // ========================================================

    val produitsDisponibles = produits.filter {
        it.actif
    }

    if (produitsDisponibles.isEmpty()) {

        arreterCarrouselAccueil()

        zoneProduits.addView(
            texte(
                "Aucun produit disponible pour le moment.",
                16f
            ).apply {
                gravity = Gravity.CENTER

                setPadding(
                    dp(12),
                    dp(30),
                    dp(12),
                    dp(30)
                )
            }
        )

        return
    }

    // ========================================================
    // 2. FONCTION TITRE DE SECTION
    // ========================================================

    fun ajouterTitreSection(
        nom: String,
        description: String
    ) {

        zoneProduits.addView(
            TextView(this).apply {

                text = nom
                textSize = 19f
                setTextColor(VERT)
                typeface = Typeface.DEFAULT_BOLD

                setPadding(
                    dp(4),
                    dp(20),
                    dp(4),
                    dp(5)
                )
            }
        )

        zoneProduits.addView(
            texte(
                description,
                12f
            ).apply {
                setPadding(
                    dp(4),
                    0,
                    dp(4),
                    dp(8)
                )
            }
        )
    }

    // ========================================================
    // 3. FONCTION PRODUITS HORIZONTAUX
    // ========================================================

    fun ajouterRangeeHorizontale(liste: List<Produit>) {
        if (liste.isEmpty()) return
        liste.chunked(2).forEach { paire ->
            val ligne = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.TOP
                setPadding(dp(2), dp(4), dp(2), dp(2))
            }
            paire.forEach { produit ->
                val conteneur = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                }
                ligne.addView(
                    conteneur,
                    LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginStart = dp(3)
                        marginEnd = dp(3)
                        bottomMargin = dp(10)
                    }
                )
                ajouterCarteProduit(
                    parent = conteneur,
                    produit = produit,
                    compact = true,
                    afficherVideoCarte = false
                )
            }
            if (paire.size == 1) ligne.addView(Space(this), LinearLayout.LayoutParams(0, 1, 1f))
            zoneProduits.addView(ligne, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ))
        }
    }

    // ========================================================
    // 4. PRODUITS CLASSES PAR CATEGORIE
    // Chaque catégorie possède sa propre rangée horizontale.
    // Aucun mélange ni doublon de produits entre les catégories.
    // ========================================================

    val groupes = produitsDisponibles
        .groupBy { produit ->
            produit.categorie.trim().ifEmpty { "Autres produits" }
        }
        .toSortedMap(String.CASE_INSENSITIVE_ORDER)

    for ((categorie, listeProduits) in groupes) {

        // Titre de la catégorie
        zoneProduits.addView(
            TextView(this).apply {
                text = "🛍️ " + categorie.replaceFirstChar {
                    if (it.isLowerCase()) it.titlecase() else it.toString()
                }
                textSize = 20f
                setTextColor(VERT)
                typeface = Typeface.DEFAULT_BOLD
                setPadding(dp(4), dp(22), dp(4), dp(8))
            },
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )

        ajouterRangeeHorizontale(listeProduits)
    }
}

// ========================================================
// FIN AFFICHAGE PRODUITS ACCUEIL
// VIE ESPOIR MARKETING
// ========================================================

                
// ========================================================
// CARTE PRODUIT — STYLE JUMIA
// VIE ESPOIR MARKETING
// GALERIE PAR GLISSEMENT SANS FLECHES
// ========================================================

private fun ajouterCarteProduit(
    parent: LinearLayout,
    produit: Produit,
    compact: Boolean = false,
    vitrine: Boolean = false,
    afficherVideoCarte: Boolean = false
) {
    val densite = resources.displayMetrics.density

    fun dp(v: Int): Int =
        (v * densite).toInt()

    val photos = produit.images.filter {
        it.isNotBlank()
    }

    // ========================================================
    // CARTE BLANCHE
    // ========================================================

    val carte = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL

        setPadding(
            dp(4), dp(4), dp(4), dp(6)
        )

        background =
            android.graphics.drawable.GradientDrawable().apply {
                setColor(Color.WHITE)
                cornerRadius = dp(14).toFloat()
                setStroke(dp(1), Color.rgb(235, 231, 222))
            }

        elevation = dp(2).toFloat()

        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply {
            setMargins(dp(2), dp(2), dp(2), dp(3))
        }
    }

    // ========================================================
    // PHOTO PRINCIPALE - GRAND FORMAT
    // VIE ESPOIR MARKETING
    // ========================================================

    val image = ImageView(this).apply {

        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            dp(if (vitrine) 250 else if (compact) 175 else 230)
        )

        scaleType = ImageView.ScaleType.CENTER_CROP

        setBackgroundColor(Color.WHITE)

        contentDescription =
            "Photos de ${produit.nom}"
    }

    // ========================================================
    // AFFICHAGE DES PHOTOS DU PRODUIT
    // ========================================================

    var positionAccueil = 0

    fun afficherPhotoAccueil() {

        if (photos.isNotEmpty()) {

            image.setImageDrawable(null)

            chargerImageProduit(
                image,
                photos[positionAccueil]
            )

        } else {

            image.setImageResource(
                android.R.drawable.ic_menu_gallery
            )
        }
    }

    afficherPhotoAccueil()
carte.addView(image)

    // Les vidéos restent accessibles dans la fiche / galerie du produit.
    // Elles ne sont pas ajoutées aux cartes de la page d'accueil.
    if (afficherVideoCarte && produit.videoUrl.isNotBlank()) {
        val ligneApercuVideo = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2), dp(7), dp(2), dp(5))
        }
        val cadreMiniature = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(66), dp(66))
            setBackgroundColor(Color.BLACK)
        }
        val miniatureVideo = ImageView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            scaleType = ImageView.ScaleType.CENTER_CROP
            contentDescription = "Aperçu vidéo de ${produit.nom}"
        }
        val sourceMiniature = produit.videoMiniature.ifBlank { photos.firstOrNull().orEmpty() }
        if (sourceMiniature.isNotBlank()) chargerImageProduit(miniatureVideo, sourceMiniature)
        val lectureMiniature = TextView(this).apply {
            text = "▶"
            textSize = 20f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = android.graphics.drawable.GradientDrawable().apply {
                shape = android.graphics.drawable.GradientDrawable.OVAL
                setColor(Color.argb(190, 20, 100, 50))
            }
            layoutParams = FrameLayout.LayoutParams(dp(38), dp(38), Gravity.CENTER)
        }
        cadreMiniature.addView(miniatureVideo)
        cadreMiniature.addView(lectureMiniature)
        ligneApercuVideo.addView(cadreMiniature)
        ligneApercuVideo.addView(texte("  ▶ Vidéo de présentation", 13f, VERT))
        ligneApercuVideo.setOnClickListener { afficherDetailProduit(produit) }
        carte.addView(ligneApercuVideo)
    }

    // ========================================================
    // GRANDE GALERIE SANS FLECHES
    // ========================================================


    fun ouvrirGalerie() {

        if (photos.isEmpty()) {
            toast("Aucune photo disponible")
            return
        }

        val dialogue =
            AlertDialog.Builder(this).create()

        val racine = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(
                dp(10), dp(10), dp(10), dp(10)
            )
            setBackgroundColor(Color.WHITE)
        }

        val titre = texte(
            produit.nom,
            18f,
            VERT
        ).apply {
            gravity = Gravity.CENTER
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, dp(5), 0, dp(10))
        }

        val grandePhoto = ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(320)
            )

            scaleType = ImageView.ScaleType.FIT_CENTER
            setBackgroundColor(Color.WHITE)
            contentDescription = "Galerie de ${produit.nom}"
        }

        val compteur = texte(
            "",
            14f,
            Color.DKGRAY
        ).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, dp(8))
        }

        var position = positionAccueil

        fun afficherPhoto() {
            compteur.text =
                "Photo ${position + 1} sur ${photos.size}"

            grandePhoto.setImageDrawable(null)

            chargerImageProduit(
                grandePhoto,
                photos[position]
            )
        }

        // ========================================================
        // GLISSEMENT DANS LA GRANDE GALERIE
        // ========================================================

        grandePhoto.setOnTouchListener(
            object : View.OnTouchListener {

                private var debutX = 0f
                private var debutY = 0f

                override fun onTouch(
                    vue: View,
                    evenement: android.view.MotionEvent
                ): Boolean {

                    when (evenement.actionMasked) {

                        android.view.MotionEvent.ACTION_DOWN -> {
                            debutX = evenement.x
                            debutY = evenement.y
                            return true
                        }

                        android.view.MotionEvent.ACTION_UP -> {
                            val dx = evenement.x - debutX
                            val dy = evenement.y - debutY

                            if (
                                kotlin.math.abs(dx) > dp(45) &&
                                kotlin.math.abs(dx) >
                                kotlin.math.abs(dy)
                            ) {
                                position = if (dx < 0) {
                                    (position + 1) % photos.size
                                } else {
                                    (position - 1 + photos.size) % photos.size
                                }

                                afficherPhoto()
                            }

                            return true
                        }

                        android.view.MotionEvent.ACTION_CANCEL -> {
                            return true
                        }
                    }

                    return true
                }
            }
        )

        // ========================================================
        // MINIATURES DANS LA GRANDE GALERIE
        // ========================================================

        val miniatures = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val defilement =
            HorizontalScrollView(this).apply {
                isHorizontalScrollBarEnabled = false
                addView(miniatures)
            }

        for ((index, chemin) in photos.withIndex()) {

            val miniature = ImageView(this).apply {

                layoutParams =
                    LinearLayout.LayoutParams(
                        dp(55),
                        dp(55)
                    ).apply {
                        setMargins(
                            dp(3), dp(3),
                            dp(3), dp(3)
                        )
                    }

                scaleType =
                    ImageView.ScaleType.CENTER_CROP

                setBackgroundColor(Color.LTGRAY)

                contentDescription =
                    "Photo ${index + 1}"
            }

            chargerImageProduit(
                miniature,
                chemin
            )

            miniature.setOnClickListener {
                position = index
                afficherPhoto()
            }

            miniatures.addView(miniature)
        }

        // ========================================================
        // CONTENU DE LA GALERIE
        // ========================================================

        racine.addView(titre)
        racine.addView(grandePhoto)
        racine.addView(compteur)
        racine.addView(defilement)

        dialogue.setView(racine)

        afficherPhoto()

        dialogue.show()

        dialogue.window?.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
    }

    // ========================================================
    // GLISSEMENT DIRECTEMENT SUR L'ACCUEIL
    // ========================================================

    image.setOnTouchListener(
        object : View.OnTouchListener {

            private var debutX = 0f
            private var debutY = 0f

            override fun onTouch(
                vue: View,
                evenement: android.view.MotionEvent
            ): Boolean {

                when (evenement.actionMasked) {

                    android.view.MotionEvent.ACTION_DOWN -> {
                        debutX = evenement.x
                        debutY = evenement.y
                        return true
                    }

                    android.view.MotionEvent.ACTION_UP -> {

                        val dx = evenement.x - debutX
                        val dy = evenement.y - debutY

                        if (
                            photos.size > 1 &&
                            kotlin.math.abs(dx) > dp(45) &&
                            kotlin.math.abs(dx) >
                            kotlin.math.abs(dy)
                        ) {
                            positionAccueil = if (dx < 0) {
                                (positionAccueil + 1) % photos.size
                            } else {
                                (positionAccueil - 1 + photos.size) % photos.size
                            }

                            afficherPhotoAccueil()

                        } else if (
                            kotlin.math.abs(dx) < dp(15) &&
                            kotlin.math.abs(dy) < dp(15)
                        ) {
                            ouvrirGalerie()
                        }

                        return true
                    }

                    android.view.MotionEvent.ACTION_CANCEL -> {
                        return true
                    }
                }

                return true
            }
        }
    )





    // ========================================================
    // OUVRIR LES DETAILS DU PRODUIT
    // ========================================================

    carte.setOnClickListener {
        afficherDetailProduit(produit)
    }

    // ========================================================
    // NOM DU PRODUIT
    // ========================================================

    carte.addView(
        texte(
            produit.nom,
            if (vitrine) 14f else if (compact) 13f else 14f,
            Color.BLACK
        ).apply {
            maxLines = 2

            ellipsize =
                android.text.TextUtils.TruncateAt.END

            setPadding(
                0, dp(5), 0, dp(3)
            )
            if (compact) {
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(34)
                )
                gravity = Gravity.CENTER_VERTICAL
            }
        }
    )

    // ========================================================
    // PRIX DU PRODUIT
    // ========================================================

    val prixNormal = produit.prix
        .replace(" ", "")
        .replace(",", "")
        .toIntOrNull() ?: 0
    val prixPromo = produit.prixPromotionnel
        .replace(" ", "")
        .replace(",", "")
        .toIntOrNull() ?: 0
    val prix = if (prixPromo > 0 && prixPromo < prixNormal) prixPromo else prixNormal

    carte.addView(
        texte(
            "${formaterNombre(prix)} FCFA",
            if (vitrine) 15f else if (compact) 13f else 17f,
            Color.rgb(34, 112, 79)
        ).apply {
            typeface = Typeface.DEFAULT_BOLD

            setPadding(
                0, dp(3), 0, dp(4)
            )
            if (compact) {
                maxLines = 2
                ellipsize = android.text.TextUtils.TruncateAt.END
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(34)
                )
            }
        }
    )

    if (prixPromo > 0 && prixPromo < prixNormal) {
        carte.addView(texte(
            "Prix habituel : ${formaterNombre(prixNormal)} FCFA",
            11f,
            Color.GRAY
        ).apply {
            paintFlags = paintFlags or android.graphics.Paint.STRIKE_THRU_TEXT_FLAG
        })
        val reduction = ((prixNormal - prixPromo) * 100) / prixNormal.coerceAtLeast(1)
        carte.addView(texte("ÉCONOMISEZ $reduction %", 10f, Color.rgb(210, 75, 30)).apply {
            typeface = Typeface.DEFAULT_BOLD
        })
    }

    // Stock détaillé disponible dans la fiche produit.
    if (!compact) {
        carte.addView(texte(
            if (produit.stock > 0) "📦 Stock : ${produit.stock}" else "Indisponible",
            11f,
            if (produit.stock > 0) VERT else Color.RED
        ))
    }

// ========================================================
// VIE ESPOIR MARKETING
// PETIT PANIER VERT - STYLE JUMIA
// PAGE D'ACCUEIL
// PHOTO GRANDE - PANIER DISCRET EN BAS A DROITE
// ========================================================

val actions = LinearLayout(this).apply {

    orientation = LinearLayout.HORIZONTAL

    gravity = Gravity.END or Gravity.CENTER_VERTICAL

    layoutParams = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.WRAP_CONTENT
    )
}

// ========================================================
// PETIT BOUTON PANIER AVEC SIGNE PLUS
// ========================================================

val petitPanier = TextView(this).apply {

    text = "🛒+"

    textSize = if (compact) 13f else 17f

    gravity = Gravity.CENTER

    setTextColor(VERT)

    background =
        android.graphics.drawable.GradientDrawable().apply {

            setColor(Color.rgb(238, 245, 239))

            cornerRadius = dp(9).toFloat()
        }

    contentDescription =
        "Ajouter ${produit.nom} au panier"

    setOnClickListener {

        if (produit.stock <= 0) {

            toast("Produit indisponible")

        } else {

            ajouterAuPanier(produit)
        }
    }
}

// ========================================================
// POSITION DU PANIER EN BAS A DROITE
// ========================================================

actions.addView(
    petitPanier,
    LinearLayout.LayoutParams(
        dp(if (compact) 34 else 45),
        dp(if (compact) 32 else 40)
    ).apply {

        setMargins(
            0,
            dp(4),
            dp(3),
            0
        )
    }
)

carte.addView(actions)

// ========================================================
// FIN PETIT PANIER - VIE ESPOIR MARKETING
// ========================================================



    // ========================================================
    // GESTION DU VENDEUR
    // ========================================================

    val compte = compteActuel()

    if (
    compte != null &&
    compte.type == "VENDEUR" &&
    compte.valide &&
    vendeurPeutUtiliser()
) {
       
        val appartient =
            produit.vendeur == compte.nom ||
            produit.entreprise == compte.entreprise

        if (appartient) {

            carte.addView(
                bouton("✏️ Gérer") {
                    afficherModifierProduit(produit)
                }
            )
        }
    }

    // ========================================================
    // AJOUTER LA CARTE A L'ACCUEIL
    // ========================================================

    parent.addView(carte)
}
 

// ========================================================
// FORMATER LES PRIX
// ========================================================

private fun formaterNombre(nombre: Int): String {
    return "%,d".format(java.util.Locale.FRANCE, nombre)
        .replace(',', ' ')
}

 // ========================================================
// DETAIL PRODUIT - GALERIE DE PHOTOS
// VIE ESPOIR MARKETING
// ========================================================

private fun afficherDetailProduit(produit: Produit) {

    val root = layoutBase()

    val densite = resources.displayMetrics.density

    fun dp(valeur: Int): Int {
        return (valeur * densite).toInt()
    }

    root.addView(
        titre("🛍️ ${produit.nom}")
    )

    // ====================================================
    // RECUPERER TOUTES LES PHOTOS
    // ====================================================

    val photos = produit.images.filter {
        it.isNotBlank()
    }

    if (photos.isNotEmpty()) {

        var position = 0

        // GRANDE PHOTO
        val grandePhoto = ImageView(this).apply {

            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(300)
            )

            scaleType = ImageView.ScaleType.FIT_CENTER

            setBackgroundColor(Color.WHITE)

            contentDescription = "Photo de ${produit.nom}"
        }

        // COMPTEUR DE PHOTOS
        val compteur = texte(
            "",
            15f,
            VERT
        ).apply {

            gravity = Gravity.CENTER

            typeface = Typeface.DEFAULT_BOLD
        }

        // AFFICHER LA PHOTO SELECTIONNEE
        fun afficherPhoto() {

            compteur.text =
                "📷 Photo ${position + 1} sur ${photos.size}"

            chargerImageProduit(
                grandePhoto,
                photos[position]
            )
        }

        root.addView(grandePhoto)

        root.addView(compteur)

        // ====================================================
        // BOUTONS PRECEDENTE ET SUIVANTE
        // ====================================================

        val navigation = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }

        val boutonPrecedent = bouton("◀ Précédente") {

            position =
                (position - 1 + photos.size) % photos.size

            afficherPhoto()
        }

        val boutonSuivant = bouton("Suivante ▶") {

            position =
                (position + 1) % photos.size

            afficherPhoto()
        }

        navigation.addView(
            boutonPrecedent,
            LinearLayout.LayoutParams(
                0,
                dp(48),
                1f
            )
        )

        navigation.addView(
            boutonSuivant,
            LinearLayout.LayoutParams(
                0,
                dp(48),
                1f
            )
        )

        root.addView(navigation)

        // ====================================================
        // MINIATURES DES PHOTOS
        // ====================================================

        root.addView(
            texte(
                "🖼️ Autres photos du produit",
                16f,
                VERT
            )
        )

        val miniatures = LinearLayout(this).apply {

            orientation = LinearLayout.HORIZONTAL

            gravity = Gravity.CENTER_VERTICAL
        }

        for ((index, chemin) in photos.withIndex()) {

            val miniature = ImageView(this).apply {

                layoutParams = LinearLayout.LayoutParams(
                    dp(75),
                    dp(75)
                ).apply {

                    setMargins(
                        dp(4),
                        dp(4),
                        dp(4),
                        dp(4)
                    )
                }

                scaleType = ImageView.ScaleType.CENTER_CROP

                setBackgroundColor(Color.LTGRAY)

                contentDescription =
                    "Photo ${index + 1} de ${produit.nom}"
            }

            chargerImageProduit(
                miniature,
                chemin
            )

            miniature.setOnClickListener {

                position = index

                afficherPhoto()
            }

            miniatures.addView(miniature)
        }

        val defilement = HorizontalScrollView(this).apply {

            isHorizontalScrollBarEnabled = false

            addView(miniatures)
        }

        root.addView(defilement)

        // ====================================================
        // GLISSER LA PHOTO A GAUCHE OU A DROITE
        // ====================================================

        grandePhoto.setOnTouchListener(
            object : View.OnTouchListener {

                private var debutX = 0f
                private var debutY = 0f

                override fun onTouch(
                    vue: View,
                    evenement: android.view.MotionEvent
                ): Boolean {

                    when (evenement.action) {

                        android.view.MotionEvent.ACTION_DOWN -> {

                            debutX = evenement.x
                            debutY = evenement.y

                            return true
                        }

                        android.view.MotionEvent.ACTION_UP -> {

                            val differenceX =
                                evenement.x - debutX

                            val differenceY =
                                evenement.y - debutY

                            if (
                                kotlin.math.abs(differenceX) > dp(45) &&
                                kotlin.math.abs(differenceX) >
                                kotlin.math.abs(differenceY)
                            ) {

                                position = if (differenceX < 0) {

                                    (position + 1) % photos.size

                                } else {

                                    (position - 1 + photos.size) %
                                        photos.size
                                }

                                afficherPhoto()
                            }

                            return true
                        }
                    }

                    return true
                }
            }
        )

        // AFFICHER LA PREMIERE PHOTO
        afficherPhoto()

    } else {

        root.addView(
            texte(
                "📷 Aucune photo disponible pour ce produit.",
                16f,
                Color.GRAY
            )
        )
    }

    // ====================================================
    // VIDEO DE PRESENTATION DU PRODUIT
    // ====================================================

    if (produit.videoUrl.isNotBlank()) {
        root.addView(
            texte("🎬 Vidéo de présentation", 17f, VERT).apply {
                typeface = Typeface.DEFAULT_BOLD
                setPadding(0, dp(14), 0, dp(8))
            }
        )

        // Le lecteur garde un format vidéo, avec une miniature visible
        // pendant le chargement afin d'éviter un écran noir avec seulement le son.
        val cadreVideo = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(230)
            ).apply { setMargins(0, dp(4), 0, dp(12)) }
            setBackgroundColor(Color.BLACK)
        }

        val lecteurVideo = VideoView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(Color.BLACK)
            contentDescription = "Vidéo de présentation de ${produit.nom}"
        }

        val apercuVideo = ImageView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            scaleType = ImageView.ScaleType.FIT_CENTER
            setBackgroundColor(Color.BLACK)
            contentDescription = "Aperçu de la vidéo de ${produit.nom}"
        }

        val sourceApercu = produit.videoMiniature.ifBlank { photos.firstOrNull().orEmpty() }
        if (sourceApercu.isNotBlank()) chargerImageProduit(apercuVideo, sourceApercu)

        val iconeLecture = TextView(this).apply {
            text = "▶"
            textSize = 30f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = android.graphics.drawable.GradientDrawable().apply {
                shape = android.graphics.drawable.GradientDrawable.OVAL
                setColor(Color.argb(185, 20, 100, 50))
            }
            layoutParams = FrameLayout.LayoutParams(dp(62), dp(62), Gravity.CENTER)
        }

        cadreVideo.addView(lecteurVideo)
        cadreVideo.addView(apercuVideo)
        cadreVideo.addView(iconeLecture)

        val commandesVideo = MediaController(this)
        commandesVideo.setAnchorView(lecteurVideo)
        lecteurVideo.setMediaController(commandesVideo)
        lecteurVideo.setOnPreparedListener { media ->
            media.isLooping = false
            apercuVideo.visibility = View.GONE
            iconeLecture.visibility = View.GONE
            lecteurVideo.start()
        }
        lecteurVideo.setOnErrorListener { _, _, _ ->
            toast("Impossible de lire cette vidéo. Vérifiez votre connexion.")
            false
        }
        lecteurVideo.setVideoURI(Uri.parse(produit.videoUrl))

        // Toucher l'aperçu lance la lecture si elle n'a pas encore commencé.
        apercuVideo.setOnClickListener {
            if (!lecteurVideo.isPlaying) lecteurVideo.start()
        }
        iconeLecture.setOnClickListener {
            if (!lecteurVideo.isPlaying) lecteurVideo.start()
        }

        root.addView(cadreVideo)
    }

    // ====================================================
    // PRIX
    // ====================================================

    val prixNormalDetail = produit.prix
        .replace(" ", "")
        .replace(",", "")
        .toIntOrNull() ?: 0
    val prixPromoDetail = produit.prixPromotionnel
        .replace(" ", "")
        .replace(",", "")
        .toIntOrNull() ?: 0
    val prix = if (prixPromoDetail > 0 && prixPromoDetail < prixNormalDetail) prixPromoDetail else prixNormalDetail

    root.addView(
        texte(
            "💰 ${formaterNombre(prix)} FCFA",
            21f,
            VERT
        ).apply {

            gravity = Gravity.CENTER

            typeface = Typeface.DEFAULT_BOLD
        }
    )

    if (prixPromoDetail > 0 && prixPromoDetail < prixNormalDetail) {
        root.addView(texte(
            "Prix habituel : ${formaterNombre(prixNormalDetail)} FCFA",
            14f,
            Color.GRAY
        ).apply {
            gravity = Gravity.CENTER
            paintFlags = paintFlags or android.graphics.Paint.STRIKE_THRU_TEXT_FLAG
        })
    }

    if (produit.marque.isNotBlank()) {
        root.addView(texte("🏷️ Marque : ${produit.marque}", 14f, VERT).apply {
            gravity = Gravity.CENTER
        })
    }
    if (produit.reference.isNotBlank()) {
        root.addView(texte("Référence : ${produit.reference}", 13f, Color.DKGRAY))
    }
    if (produit.variantes.isNotBlank()) {
        root.addView(texte("Variantes : ${produit.variantes}", 14f, Color.DKGRAY))
    }

    // ====================================================
    // ENTREPRISE
    // ====================================================

    root.addView(
        texte(
            "🏢 ${
                produit.entreprise.ifEmpty {
                    "Vendeur"
                }
            }",
            16f,
            OR
        ).apply {

            gravity = Gravity.CENTER
        }
    )

    // ====================================================
    // CATEGORIE
    // ====================================================

    root.addView(
        texte(
            "🏷️ ${produit.categorie}",
            15f,
            Color.DKGRAY
        )
    )

    // ====================================================
    // DESCRIPTION
    // ====================================================

    root.addView(
        texte(
            produit.description.ifEmpty {
                "Aucune description disponible."
            },
            16f
        )
    )

    // ====================================================
    // STOCK
    // ====================================================

    root.addView(
        texte(
            if (produit.stock > 0) {
                "📦 Stock disponible : ${produit.stock}"
            } else {
                "⚠️ Produit indisponible"
            },
            16f,
            if (produit.stock > 0) VERT else Color.RED
        )
    )

    // ====================================================
    // AVIS CLIENTS
    // ====================================================

    root.addView(
        bouton("⭐ Voir les avis et donner une note") {
            afficherAvisProduit(produit)
        }
    )

    // ====================================================
    // AJOUTER AU PANIER
    // ====================================================

    root.addView(
        boutonVert("🛒 Ajouter au panier") {

            if (produit.stock <= 0) {

                toast("Produit indisponible")

            } else {

                ajouterAuPanier(produit)
            }
        }
    )

    // ====================================================
    // PARTAGER LE PRODUIT
    // ====================================================

    root.addView(
        bouton("📤 Partager le produit") {

            partagerProduit(produit)
        }
    )

    // ====================================================
    // RETOUR
    // ====================================================

    root.addView(
        bouton("⬅️ Retour") {

            onBackPressed()
        }
    )

    // AFFICHER L'ECRAN
    setContentView(
        scroll(root)
    )
}
// ========================================================
// AVIS CLIENTS - NOTES, COMMENTAIRES ET MODERATION
// COLLECTION FIRESTORE : AvisClients
// ========================================================

private fun afficherAvisProduit(produit: Produit) {
    val utilisateur = FirebaseAuth.getInstance().currentUser
    val uidAdmin = "1kpZWN50IHhvz4y4OxS60MVjckx1"
    val estAdminAvis = adminConnecte ||
        (utilisateur != null && utilisateur.uid == uidAdmin)

    val root = layoutBase()
    val densite = resources.displayMetrics.density
    fun dp(v: Int) = (v * densite).toInt()

    root.addView(titre("⭐ Avis clients : " + produit.nom))

    val resume = texte("Chargement des avis...", 15f, VERT)
    root.addView(resume)

    val listeAvis = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
    }
    root.addView(listeAvis)

    root.addView(
        texte("Votre expérience compte !", 18f, VERT).apply {
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, dp(18), 0, dp(6))
        }
    )

    val champNom = EditText(this).apply {
        hint = "Votre nom (facultatif)"
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
        setSingleLine(true)
    }
    root.addView(champNom)

    val choixNote = Spinner(this)
    val optionsNotes = listOf(
        "5 étoiles - Excellent",
        "4 étoiles - Très bien",
        "3 étoiles - Bien",
        "2 étoiles - Moyen",
        "1 étoile - Décevant"
    )
    choixNote.adapter = android.widget.ArrayAdapter(
        this,
        android.R.layout.simple_spinner_dropdown_item,
        optionsNotes
    )
    root.addView(choixNote)

    val champCommentaire = EditText(this).apply {
        hint = "Écrivez votre commentaire (1000 caractères maximum)"
        minLines = 3
        maxLines = 6
        inputType = InputType.TYPE_CLASS_TEXT or
            InputType.TYPE_TEXT_FLAG_MULTI_LINE or
            InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
    }
    root.addView(champCommentaire)

    val boutonPublier = boutonVert("Publier mon avis") {}
    root.addView(boutonPublier)

    val message = texte("", 14f, VERT)
    root.addView(message)

    fun chargerListeAvis() {
        listeAvis.removeAllViews()
        resume.text = "Chargement des avis..."

        var requete = db.collection("AvisClients")
            .whereEqualTo("produitId", produit.id)

        if (!estAdminAvis) {
            requete = requete.whereEqualTo("visible", true)
        }

        requete.get()
            .addOnSuccessListener { resultat ->
                val documents = resultat.documents.sortedByDescending { document ->
                    document.getTimestamp("dateCreation")?.toDate()?.time ?: 0L
                }

                val avisVisibles = documents.filter {
                    it.getBoolean("visible") == true
                }
                val moyenne = if (avisVisibles.isNotEmpty()) {
                    avisVisibles.map { (it.getLong("note") ?: 0L).toDouble() }.average()
                } else 0.0

                resume.text = if (avisVisibles.isNotEmpty()) {
                    "★ " + "%.1f".format(java.util.Locale.FRANCE, moyenne) +
                        "/5 — " + avisVisibles.size + " avis publiés"
                } else {
                    "☆☆☆☆☆ — Aucun avis publié pour le moment"
                }

                if (documents.isEmpty()) {
                    listeAvis.addView(
                        texte("Soyez le premier à donner votre avis sur ce produit.", 14f, Color.GRAY)
                    )
                }

                documents.forEach { document ->
                    val visible = document.getBoolean("visible") == true
                    val nomClient = document.getString("clientNom").orEmpty()
                        .ifBlank { "Client" }
                    val note = (document.getLong("note") ?: 0L).toInt().coerceIn(1, 5)
                    val commentaire = document.getString("commentaire").orEmpty()
                    val reponse = document.getString("reponseAdmin").orEmpty()

                    val carteAvis = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        setPadding(dp(12), dp(10), dp(12), dp(10))
                        setBackgroundColor(
                            if (visible) Color.rgb(245, 249, 246)
                            else Color.rgb(239, 239, 239)
                        )
                    }

                    carteAvis.addView(
                        texte(
                            nomClient + "  " + "★".repeat(note) + "☆".repeat(5 - note),
                            15f,
                            VERT
                        )
                    )
                    carteAvis.addView(texte(commentaire, 14f, Color.DKGRAY))

                    if (reponse.isNotBlank()) {
                        carteAvis.addView(
                            texte("Réponse de la boutique : " + reponse, 14f, VERT)
                        )
                    }

                    if (estAdminAvis) {
                        carteAvis.addView(
                            texte(
                                if (visible) "Avis visible par les clients" else "Avis masqué",
                                12f,
                                Color.GRAY
                            )
                        )

                        val actions = LinearLayout(this).apply {
                            orientation = LinearLayout.HORIZONTAL
                        }

                        actions.addView(
                            bouton(if (visible) "Masquer" else "Afficher") {
                                document.reference.update("visible", !visible)
                                    .addOnSuccessListener { chargerListeAvis() }
                                    .addOnFailureListener {
                                        toast("Modification impossible : " + it.message)
                                    }
                            },
                            LinearLayout.LayoutParams(0, dp(46), 1f)
                        )

                        actions.addView(
                            bouton("Répondre") {
                                val champReponse = EditText(this).apply {
                                    hint = "Réponse officielle de la boutique"
                                    setText(reponse)
                                    minLines = 2
                                }
                                AlertDialog.Builder(this)
                                    .setTitle("Répondre à l'avis")
                                    .setView(champReponse)
                                    .setNegativeButton("Annuler", null)
                                    .setPositiveButton("Envoyer") { _, _ ->
                                        document.reference.update(
                                            "reponseAdmin",
                                            champReponse.text.toString().trim()
                                        ).addOnSuccessListener {
                                            chargerListeAvis()
                                        }.addOnFailureListener {
                                            toast("Réponse impossible : " + it.message)
                                        }
                                    }
                                    .show()
                            },
                            LinearLayout.LayoutParams(0, dp(46), 1f)
                        )

                        actions.addView(
                            bouton("Supprimer") {
                                AlertDialog.Builder(this)
                                    .setTitle("Supprimer cet avis ?")
                                    .setMessage("Cette suppression est définitive.")
                                    .setNegativeButton("Annuler", null)
                                    .setPositiveButton("Supprimer") { _, _ ->
                                        document.reference.delete()
                                            .addOnSuccessListener { chargerListeAvis() }
                                            .addOnFailureListener {
                                                toast("Suppression impossible : " + it.message)
                                            }
                                    }
                                    .show()
                            },
                            LinearLayout.LayoutParams(0, dp(46), 1f)
                        )

                        carteAvis.addView(actions)
                    }

                    if (estAdminAvis && !visible) {
                        carteAvis.addView(
                            texte(
                                "Avis masqué — visible uniquement par l'administration.",
                                12f,
                                Color.GRAY
                            )
                        )
                    }

                    val separateur = View(this).apply {
                        setBackgroundColor(Color.rgb(225, 232, 226))
                    }
                    listeAvis.addView(carteAvis)
                    listeAvis.addView(
                        separateur,
                        LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            dp(1)
                        )
                    )
                }
            }
            .addOnFailureListener { erreur ->
                resume.text = "Impossible de charger les avis : " + erreur.message
            }
    }

    boutonPublier.setOnClickListener {
        val commentaire = champCommentaire.text.toString().trim()
        val nomClient = champNom.text.toString().trim()
        val note = 5 - choixNote.selectedItemPosition

        if (commentaire.isBlank()) {
            champCommentaire.error = "Écrivez votre commentaire"
            return@setOnClickListener
        }
        if (commentaire.length > 1000) {
            champCommentaire.error = "1000 caractères maximum"
            return@setOnClickListener
        }

        boutonPublier.isEnabled = false
        message.text = "Enregistrement de votre avis..."

        fun enregistrerAvis(uid: String) {
            if (uid.isBlank()) {
                message.text = "Impossible d'identifier votre session."
                boutonPublier.isEnabled = true
                return
            }

            val avis = hashMapOf<String, Any>(
                "produitId" to produit.id,
                "clientId" to uid,
                "clientNom" to nomClient,
                "note" to note,
                "commentaire" to commentaire,
                "dateCreation" to com.google.firebase.firestore.FieldValue.serverTimestamp(),
                "visible" to true,
                "reponseAdmin" to ""
            )

            db.collection("AvisClients")
                .add(avis)
                .addOnSuccessListener {
                    champCommentaire.text.clear()
                    message.text = "Merci ! Votre avis a été publié."
                    boutonPublier.isEnabled = true
                    chargerListeAvis()
                }
                .addOnFailureListener { erreur ->
                    message.text = "Publication impossible : " + erreur.message
                    boutonPublier.isEnabled = true
                }
        }

        val utilisateurActuel = FirebaseAuth.getInstance().currentUser
        if (utilisateurActuel != null) {
            enregistrerAvis(utilisateurActuel.uid)
        } else {
            FirebaseAuth.getInstance().signInAnonymously()
                .addOnSuccessListener { resultat ->
                    enregistrerAvis(resultat.user?.uid.orEmpty())
                }
                .addOnFailureListener { erreur ->
                    message.text = "Connexion impossible : " + erreur.message
                    boutonPublier.isEnabled = true
                }
        }
    }

    root.addView(
        bouton("⬅️ Retour au produit") {
            afficherDetailProduit(produit)
        }
    )

    chargerListeAvis()
    setContentView(scroll(root))
}

// ========================================================
// ========================================================
// OUVERTURE DIRECTE D'UN PRODUIT
// VIE ESPOIR MARKETING
// LIEN PARTAGE WHATSAPP - FACEBOOK
// ========================================================
// ========================================================

private fun ouvrirProduitParId(
    produitId: String
) {
    val produitTrouve = produits.find {
        it.id.toString() == produitId
    }

    if (produitTrouve != null) {

        afficherDetailProduit(produitTrouve)

    } else {

        toast(
            "Produit introuvable. Actualisez la boutique."
        )
    }
}
 
// ========================================================
// VIE ESPOIR MARKETING
// PANIER COMPLET
// PHOTOS + COMPTEUR + QUANTITES + COMMANDES
// ========================================================

// ========================================================
// 1. COMPTEUR DES ARTICLES DU PANIER
// ========================================================

private fun nombreArticlesPanier(): Int {

    return panier.sumOf { it.quantite }
}

// ========================================================
// 2. AJOUTER UN PRODUIT AU PANIER
// ========================================================

private fun ajouterAuPanier(
    produit: Produit
) {

    val existant = panier.find {
        it.produitId == produit.id
    }

    if (existant != null) {

        if (existant.quantite < produit.stock) {

            existant.quantite++

        } else {

            toast("Stock maximum atteint")
            return
        }

    } else {

        if (produit.stock <= 0) {
            toast("Produit indisponible")
            return
        }

        panier.add(
            PanierItem(
                produitId = produit.id,
                nom = produit.nom,
                prix = (produit.prixPromotionnel.takeIf { it.isNotBlank() } ?: produit.prix)
                    .replace(" ", "")
                    .replace(",", "")
                    .toIntOrNull() ?: 0,
                quantite = 1,
                images = produit.images.toMutableList()
            )
        )
    }

    sauvegarderPanier()

    toast(
        "Produit ajouté au panier (${nombreArticlesPanier()})"
    )
}

// ========================================================
// 3. AFFICHER LE PANIER AVEC LES PHOTOS
// ========================================================

private fun afficherPanier() {

    val root = layoutBase()

    root.addView(
        titre(
            "🛒 Mon panier (${nombreArticlesPanier()})"
        )
    )

    // ====================================================
    // PANIER VIDE
    // ====================================================

    if (panier.isEmpty()) {

        root.addView(
            texte(
                "Votre panier est vide.",
                18f
            ).apply {

                gravity = Gravity.CENTER

                setPadding(
                    10, 40, 10, 40
                )
            }
        )

    } else {

        var total = 0

        // ================================================
        // PARCOURIR LES PRODUITS DU PANIER
        // ================================================

        for (item in panier) {

            val bloc = LinearLayout(this).apply {

                orientation = LinearLayout.VERTICAL

                setPadding(
                    12, 12, 12, 12
                )

                setBackgroundColor(Color.WHITE)

                layoutParams =
                    LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply {

                        setMargins(
                            0, 5, 0, 5
                        )
                    }
            }

            // ============================================
            // PHOTO REELLE DU PRODUIT
            // ============================================

            val imagePanier = ImageView(this).apply {

                layoutParams =
                    LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        (180 * resources.displayMetrics.density).toInt()
                    )

                scaleType =
                    ImageView.ScaleType.FIT_CENTER

                setBackgroundColor(Color.WHITE)

                contentDescription =
                    "Photo de ${item.nom}"
            }

            val photoProduit =
                item.images.firstOrNull()

            if (!photoProduit.isNullOrBlank()) {

                chargerImageProduit(
                    imagePanier,
                    photoProduit
                )

            } else {

                imagePanier.setImageResource(
                    android.R.drawable.ic_menu_gallery
                )
            }

            bloc.addView(imagePanier)

            // ============================================
            // NOM DU PRODUIT
            // ============================================

            bloc.addView(
                texte(
                    item.nom,
                    19f,
                    VERT
                ).apply {

                    typeface =
                        Typeface.DEFAULT_BOLD
                }
            )

            // ============================================
            // PRIX DU PRODUIT
            // ============================================

            bloc.addView(
                texte(
                    "${formaterNombre(item.prix)} FCFA",
                    16f
                )
            )

            // ============================================
            // QUANTITE DU PRODUIT
            // ============================================

            bloc.addView(
                texte(
                    "Quantité : ${item.quantite}",
                    16f
                )
            )

   
// ============================================
// SOUS-TOTAL DU PRODUIT
// VIE ESPOIR MARKETING - CORRIGE
// ============================================

val sousTotal =
    item.prix.toLong() *
    item.quantite

bloc.addView(
    texte(
        "Sous-total : ${formaterNombre(sousTotal.toInt())} FCFA",
        16f,
        VERT
    )
)


            // ============================================
            // BOUTON AJOUTER UNE QUANTITE
            // ============================================

            bloc.addView(
                bouton(
                    "➕ Ajouter 1"
                ) {

                    val produit =
                        produits.find {
                            it.id == item.produitId
                        }

                    if (
                        produit != null &&
                        item.quantite < produit.stock
                    ) {

                        item.quantite++

                        sauvegarderPanier()

                        afficherPanier()

                    } else {

                        toast(
                            "Stock maximum atteint ou produit indisponible"
                        )
                    }
                }
            )

            // ============================================
            // BOUTON DIMINUER UNE QUANTITE
            // ============================================

            bloc.addView(
                bouton(
                    "➖ Retirer 1"
                ) {

                    if (item.quantite > 1) {

                        item.quantite--

                    } else {

                        panier.remove(item)
                    }

                    sauvegarderPanier()

                    afficherPanier()
                }
            )

            // ============================================
            // AFFICHER LE BLOC DU PRODUIT
            // ============================================

            root.addView(bloc)

            total += (
                item.prix.toLong() *
                item.quantite
            ).toInt()
        }

        // ================================================
        // TOTAL GENERAL DU PANIER
        // ================================================

        root.addView(
            texte(
                "TOTAL : ${formaterNombre(total)} FCFA",
                22f,
                VERT
            ).apply {

                gravity = Gravity.CENTER

                typeface =
                    Typeface.DEFAULT_BOLD

                setPadding(
                    10, 25, 10, 25
                )
            }
        )

        // ================================================
        // CONTINUER LA COMMANDE
        // ================================================

        root.addView(
            boutonVert(
                "✅ Continuer la commande"
            ) {

                demanderInfosCommande(total)
            }
        )

        // ================================================
        // VIDER LE PANIER
        // ================================================

        root.addView(
            bouton(
                "🗑️ Vider le panier"
            ) {

                panier.clear()

                sauvegarderPanier()

                afficherPanier()
            }
        )
    }

    // ====================================================
    // AFFICHAGE FINAL DU PANIER
    // ====================================================

    setContentView(
        scroll(root)
    )
}

// ========================================================
// FIN PANIER COMPLET
// VIE ESPOIR MARKETING
// ========================================================



// ========================================================  
// INFORMATIONS COMMANDE  
// ========================================================  

private fun demanderInfosCommande(total: Int) {

    val box = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(20, 5, 20, 5)
    }

    val client = EditText(this).apply {
        hint = "Nom du client"
    }

    val tel = EditText(this).apply {
        hint = "Téléphone"
        inputType = InputType.TYPE_CLASS_PHONE
    }

    val adresse = EditText(this).apply {
        hint = "Adresse de livraison"
        minLines = 2
    }

    box.addView(client)
    box.addView(tel)
    box.addView(adresse)

    val dialogue = AlertDialog.Builder(this)
        .setTitle("📦 Informations de commande")
        .setView(box)
        .setNegativeButton("Annuler", null)
        .setPositiveButton("Continuer", null)
        .create()

    dialogue.setOnShowListener {

        dialogue.getButton(AlertDialog.BUTTON_POSITIVE)
            .setOnClickListener {

                val nom = client.text.toString().trim()
                val telephone = tel.text.toString().trim()
                val adresseTexte = adresse.text.toString().trim()

                if (nom.isEmpty()) {
                    toast("Nom du client obligatoire")
                    return@setOnClickListener
                }

                if (telephone.isEmpty()) {
                    toast("Téléphone obligatoire")
                    return@setOnClickListener
                }

                if (adresseTexte.isEmpty()) {
                    toast("Adresse obligatoire")
                    return@setOnClickListener
                }

                dialogue.dismiss()

                choisirPaiementCommande(
                    nom,
                    telephone,
                    adresseTexte,
                    total
                )
            }
    }

    dialogue.show()
}

// ========================================================  
// PAIEMENT  
// ========================================================  

private fun choisirPaiementCommande(
    client: String,
    telephone: String,
    adresse: String,
    total: Int
) {

    val choix = arrayOf(
        "💵 Paiement en espèces",
        "💳 Paiement en ligne",
        "🚚 Paiement à la livraison"
    )

    AlertDialog.Builder(this)
        .setTitle("💳 Choisissez le mode de paiement")
        .setItems(choix) { _, position ->

            val paiement = when (position) {
                0 -> "Espèces"
                1 -> "Paiement en ligne"
                2 -> "Paiement à la livraison"
                else -> return@setItems
            }

            confirmerCommande(
                client,
                telephone,
                adresse,
                total,
                paiement
            )
        }
        .setNegativeButton("Annuler", null)
        .show()
}

 
 // ========================================================
 // CONFIRMATION COMMANDE
 // FIREBASE FIRESTORE
 // VIE ESPOIR MARKETING
 // ========================================================

private fun confirmerCommande(
    client: String,
    telephone: String,
    adresse: String,
    total: Int,
    paiement: String
) {

    if (panier.isEmpty()) {
        toast("Votre panier est vide")
        return
    }

    val produitsCommande = panier.joinToString(", ") {
        "${it.nom} x${it.quantite}"
    }

    AlertDialog.Builder(this)
        .setTitle("📋 Récapitulatif de la commande")
        .setMessage(
            """
            Client : $client

            Téléphone : $telephone

            Adresse : $adresse

            Produits :
            $produitsCommande

            Total :
            ${formaterNombre(total)} FCFA

            Paiement :
            $paiement
            """.trimIndent()
        )
        .setNegativeButton("Modifier", null)
        .setPositiveButton("Confirmer la commande") { _, _ ->

            // ENREGISTREMENT REEL DANS FIREBASE

            enregistrerCommandeEnLigne(
                client,
                telephone,
                adresse,
                paiement
            )
        }
        .show()
}


// ========================================================
// ENREGISTRER COMMANDE EN LIGNE
// VIE ESPOIR MARKETING - FIREBASE
// ========================================================

private fun enregistrerCommandeEnLigne(
    client: String,
    telephone: String,
    adresse: String,
    paiement: String
) {

    val utilisateur =
        FirebaseAuth.getInstance().currentUser

    if (utilisateur == null) {
        toast("Connectez-vous avant de commander")
        return
    }

    if (panier.isEmpty()) {
        toast("Votre panier est vide")
        return
    }

    val uidVieEspoir =
        "1kpZWN50IHhvz4y4OxS60MVjckx1"

    // Vérifier les produits et les stocks
    for (item in panier) {

        val produit = produits.find {
            it.id == item.produitId
        }

        if (produit == null) {
            toast("Produit introuvable : ${item.nom}")
            return
        }

        if (item.quantite <= 0 || item.quantite > produit.stock) {
            toast("Stock insuffisant : ${item.nom}")
            return
        }

        if (produit.vendeurId.isBlank()) {

            val entreprise = produit.entreprise.trim()

            if (
                entreprise.equals("Vie Espoir Marketing", true) ||
                entreprise.equals("Vie Espoir", true)
            ) {
                produit.vendeurId = uidVieEspoir
            } else {
                toast("Vendeur non identifié : ${item.nom}")
                return
            }
        }
    }

    val db = FirebaseFirestore.getInstance()

    val batch = db.batch()

    val date = System.currentTimeMillis()

    val commandesCreees = mutableListOf<Commande>()

    val groupes = panier.groupBy { item ->
        produits.find {
            it.id == item.produitId
        }!!.vendeurId
    }

    // Préparer une commande par vendeur
    for ((vendeurId, articles) in groupes) {

        val id = java.util.UUID.randomUUID().toString()

        val listeProduits = articles.joinToString(", ") {
            "${it.nom} x${it.quantite}"
        }

        val montant = articles.sumOf {
            it.prix.toLong() * it.quantite.toLong()
        }

        val commande = Commande(
            id = id,
            clientId = utilisateur.uid,
            client = client,
            telephone = telephone,
            adresse = adresse,
            produit = listeProduits,
            montant = montant.toString(),
            paiement = paiement,
            statut = "Nouvelle",
            vendeurId = vendeurId,
            dateCommande = date
        )

        commandesCreees.add(commande)

        val donnees = hashMapOf<String, Any>(
            "id" to id,
            "clientId" to utilisateur.uid,
            "client" to client,
            "telephone" to telephone,
            "adresse" to adresse,
            "produit" to listeProduits,
            "montant" to montant.toString(),
            "paiement" to paiement,
            "statut" to "Nouvelle",
            "vendeurId" to vendeurId,
            "dateCommande" to date
        )

        batch.set(
            db.collection("Commandes").document(id),
            donnees
        )
    }

    // Envoyer toutes les commandes à Firebase
    batch.commit()
        .addOnSuccessListener {

            commandes.addAll(commandesCreees)

            sauvegarderCommandes()

            // Déduire le stock local après succès Firebase
            for (item in panier) {

                val produit = produits.find {
                    it.id == item.produitId
                }

                if (produit != null) {
                    produit.stock =
                        (produit.stock - item.quantite).coerceAtLeast(0)
                }
            }

            sauvegarderProduits()

            panier.clear()
            sauvegarderPanier()

            enregistrerEvenement(
                "Nouvelle commande de $client"
            )

            toast("✅ Commande enregistrée dans Firebase")

            afficherAccueil()
        }
        .addOnFailureListener { erreur ->

            toast(
                "Échec de l'enregistrement : ${erreur.message}"
            )
        }
}

 
 // ========================================================
 // VIE ESPOIR MARKETING
 // AFFICHAGE SECURISE DES COMMANDES
 // ========================================================


private fun proposerSuppressionCommandeLivree(commandeId: String, recharger: () -> Unit) {
    AlertDialog.Builder(this)
        .setTitle("Supprimer cette commande ?")
        .setMessage("La suppression est définitive et réservée aux commandes livrées. Voulez-vous continuer ?")
        .setNegativeButton("GARDER", null)
        .setPositiveButton("SUPPRIMER") { _, _ ->
            val reference = FirebaseFirestore.getInstance().collection("Commandes").document(commandeId)
            reference.get()
                .addOnSuccessListener { document ->
                    val statut = document.getString("statut") ?: ""
                    if (!document.exists() || !statut.trim().equals("Livrée", ignoreCase = true)) {
                        toast("Seule une commande livrée peut être supprimée.")
                        recharger()
                        return@addOnSuccessListener
                    }
                    reference.delete()
                        .addOnSuccessListener {
                            toast("Commande livrée supprimée.")
                            recharger()
                        }
                        .addOnFailureListener { erreur ->
                            toast("Suppression impossible : ${erreur.localizedMessage}")
                        }
                }
                .addOnFailureListener { erreur ->
                    toast("Vérification impossible : ${erreur.localizedMessage}")
                }
        }
        .show()
}

private fun afficherMesCommandes() {

    try {
        val compte = compteActuel()

        if (compte == null) {
            afficherConnexion()
            return
        }

        val uid = FirebaseAuth.getInstance().currentUser?.uid

        if (uid == null) {
            toast("Veuillez vous connecter")
            afficherConnexion()
            return
        }

        val uidAdmin = "1kpZWN50IHhvz4y4OxS60MVjckx1"

        val estAdmin =
            compte.id == uidAdmin ||
            uid == uidAdmin ||
            compte.type.equals("admin", ignoreCase = true)

        val root = layoutBase()

        root.setPadding(16, 16, 16, 20)
        root.setBackgroundColor(Color.rgb(244, 248, 245))

        root.addView(
            texte("MES COMMANDES", 23f).apply {
                setTextColor(Color.rgb(20, 95, 53))
                setTypeface(null, android.graphics.Typeface.BOLD)
                setPadding(5, 15, 5, 15)
            }
        )

        val message = texte("Chargement des commandes...", 15f)
        root.addView(message)

        val liste = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        root.addView(liste)

        setContentView(scroll(root))

        val collectionCommandes = FirebaseFirestore.getInstance().collection("Commandes")
        val requeteCommandes = if (!estAdmin && compte.type.equals("client", ignoreCase = true)) {
            collectionCommandes.whereEqualTo("clientId", uid)
        } else {
            collectionCommandes
        }

        requeteCommandes.addSnapshotListener { resultat, erreurFirebase ->

                if (erreurFirebase != null) {
                    Log.e("SUIVI_CLIENT", "Erreur écoute commandes", erreurFirebase)
                    message.text = "Impossible de suivre les commandes : ${erreurFirebase.localizedMessage}"
                    return@addSnapshotListener
                }
                if (resultat == null) {
                    message.text = "Aucune information reçue pour le moment."
                    return@addSnapshotListener
                }

                try {
                    liste.removeAllViews()

                    val commandes = resultat.documents.mapNotNull { document ->

                        try {
                            Commande(
                                id = document.getString("id")
                                    ?: document.id,
                                clientId = document.getString("clientId") ?: "",
                                client = document.getString("client") ?: "",
                                telephone = document.getString("telephone") ?: "",
                                adresse = document.getString("adresse") ?: "",
                                produit = document.getString("produit") ?: "",
                                montant = document.get("montant")?.toString() ?: "0",
                                paiement = document.getString("paiement") ?: "",
                                statut = document.getString("statut") ?: "Nouvelle",
                                vendeurId = document.getString("vendeurId") ?: "",
                                dateCommande = when (val date = document.get("dateCommande")) {
    is Number -> date.toLong()
    is com.google.firebase.Timestamp -> date.toDate().time
    else -> 0L
},
                                livreurNom = document.getString("livreurNom") ?: "",
                                livreurTelephone = document.getString("livreurTelephone") ?: ""
                            )
                        } catch (e: Exception) {
                            Log.e(
                                "COMMANDES",
                                "Document ignoré : ${document.id}",
                                e
                            )
                            null
                        }
                    }

                    val mesCommandes = commandes.filter { commande ->
                        estAdmin ||
                        commande.clientId == uid ||
                        commande.clientId == compte.id ||
                        commande.vendeurId == uid ||
                        commande.vendeurId == compte.id
                    }

                    message.text = if (mesCommandes.isEmpty()) {
                        "Aucune commande trouvée."
                    } else {
                        "${mesCommandes.size} commande(s) trouvée(s)"
                    }

                    for (commande in mesCommandes.sortedByDescending {
                        it.dateCommande
                    }) {

                        try {
                            val carte = LinearLayout(this).apply {
                                orientation = LinearLayout.VERTICAL
                                setPadding(16, 16, 16, 16)

                                background =
                                    android.graphics.drawable.GradientDrawable().apply {
                                        setColor(Color.WHITE)
                                        cornerRadius = 18f
                                        setStroke(
                                            1,
                                            Color.rgb(225, 235, 228)
                                        )
                                    }

                                layoutParams = LinearLayout.LayoutParams(
                                    LinearLayout.LayoutParams.MATCH_PARENT,
                                    LinearLayout.LayoutParams.WRAP_CONTENT
                                ).apply {
                                    bottomMargin = 14
                                }
                            }

                            carte.addView(
                                texte("Commande : ${commande.id}", 13f)
                            )

                            carte.addView(
                                texte("Client : ${commande.client}", 16f)
                            )

                            carte.addView(
                                texte("Téléphone : ${commande.telephone}", 14f)
                            )

                            carte.addView(
                                texte("Adresse : ${commande.adresse}", 14f)
                            )

                            carte.addView(
                                texte("Produit : ${commande.produit}", 16f)
                            )

                            carte.addView(
                                texte(
                                    "Montant : ${commande.montant} FCFA",
                                    17f
                                ).apply {
                                    setTextColor(Color.rgb(20, 125, 60))
                                    setTypeface(
                                        null,
                                        android.graphics.Typeface.BOLD
                                    )
                                }
                            )

                            carte.addView(
                                texte("Paiement : ${commande.paiement}", 14f)
                            )
                            if (commande.livreurNom.isNotBlank()) {
                                carte.addView(texte("🚚 Livreur : ${commande.livreurNom}", 14f))
                            }
                            if (commande.livreurTelephone.isNotBlank()) {
                                carte.addView(texte("📞 Téléphone du livreur : ${commande.livreurTelephone}", 14f))
                            }

                            carte.addView(
                                texte("📍 ÉTAT ACTUEL : ${commande.statut}", 16f).apply {
                                    setTextColor(Color.rgb(20, 125, 60))
                                    setTypeface(null, android.graphics.Typeface.BOLD)
                                }
                            )
                            val etapesSuivi = listOf(
                                "Nouvelle", "Confirmée", "En préparation",
                                "Livreur attribué", "Produits récupérés",
                                "En cours", "Livrée"
                            )
                            val statutActuel = commande.statut.trim()
                            val indexEtape = when {
                                statutActuel.equals("Nouvelle", true) -> 0
                                statutActuel.equals("Confirmée", true) ||
                                    statutActuel.equals("Confirmee", true) -> 1
                                statutActuel.contains("préparation", true) ||
                                    statutActuel.contains("preparation", true) -> 2
                                statutActuel.equals("Attribuée", true) ||
                                    statutActuel.equals("Attribuee", true) ||
                                    statutActuel.equals("Acceptée", true) ||
                                    statutActuel.equals("Acceptee", true) -> 3
                                statutActuel.equals("Produits récupérés", true) ||
                                    statutActuel.equals("Produits recuperes", true) -> 4
                                statutActuel.equals("En cours", true) -> 5
                                statutActuel.equals("Livrée", true) ||
                                    statutActuel.equals("Livree", true) -> 6
                                else -> -1
                            }
                            carte.addView(
                                texte(
                                    if (statutActuel.equals("Annulée", true) ||
                                        statutActuel.equals("Annulee", true) ||
                                        statutActuel.equals("Problème", true) ||
                                        statutActuel.equals("Probleme", true)
                                    ) {
                                        "⚠️ Cette commande nécessite une attention particulière : $statutActuel"
                                    } else {
                                        "SUIVI DE VOTRE COMMANDE\n" +
                                        etapesSuivi.mapIndexed { index, etape ->
                                            (if (indexEtape >= index && indexEtape >= 0) "✅ " else "○ ") + etape
                                        }.joinToString("\n")
                                    },
                                    14f
                                ).apply {
                                    setPadding(0, 8, 0, 8)
                                }
                            )

                            carte.addView(
                                texte(
                                    "Date : ${
                                        android.text.format.DateFormat.format(
                                            "dd/MM/yyyy HH:mm",
                                            commande.dateCommande
                                        )
                                    }",
                                    13f
                                )
                            )

                            val estMaCommandeClient = commande.clientId == uid || commande.clientId == compte.id
                            val estMaCommandeVendeur = commande.vendeurId == uid || commande.vendeurId == compte.id
                            if (commande.statut.trim().equals("Livrée", ignoreCase = true) &&
                                (estAdmin || estMaCommandeClient || estMaCommandeVendeur)
                            ) {
                                val libelleSuppression = when {
                                    estAdmin -> "🗑️ SUPPRIMER CETTE COMMANDE (ADMIN)"
                                    estMaCommandeVendeur -> "🗑️ SUPPRIMER DE MES COMMANDES VENDEUR"
                                    else -> "🗑️ SUPPRIMER DE MES COMMANDES"
                                }
                                carte.addView(bouton(libelleSuppression) {
                                    proposerSuppressionCommandeLivree(commande.id) { afficherMesCommandes() }
                                })
                            }
                            liste.addView(carte)

                        } catch (e: Exception) {
                            Log.e(
                                "COMMANDES",
                                "Erreur affichage commande ${commande.id}",
                                e
                            )
                        }
                    }

                } catch (e: Exception) {
                    Log.e("COMMANDES", "Erreur traitement commandes", e)
                    message.text = "Erreur pendant l'affichage des commandes."
                    toast("Erreur d'affichage des commandes")
                }
            }

    } catch (e: Exception) {
        Log.e("COMMANDES", "Erreur ouverture page commandes", e)
        toast("Erreur lors de l'ouverture des commandes")
    }
}

// ========================================================  
// RECHERCHE  
// ========================================================  

private fun afficherProduits(  
    rechercheTexte: String  
) {  

    val root =  
        layoutBase()  

    root.addView(  
        titre(  
            "🛍️ Produits"  
        )  
    )  

    val recherche =  
        EditText(this).apply {  

            hint =  
                "🔎 Rechercher..."  

            setSingleLine(true)  

            setText(  
                rechercheTexte  
            )  
        }  

    root.addView(  
        recherche  
    )  

    root.addView(  
        boutonVert(  
            "🔎 Rechercher"  
        ) {  

            afficherProduits(  
                recherche.text  
                    .toString()  
                    .trim()  
            )  
        }  
    )  

    val liste =  
        LinearLayout(this).apply {  

            orientation =  
                LinearLayout.VERTICAL  
        }  

    root.addView(  
        liste  
    )  

    val mot =  
        rechercheTexte.lowercase(  
            Locale.getDefault()  
        )  

    var nombre = 0  

    for (produit in produits) {  

        val nom =  
            produit.nom.lowercase(  
                Locale.getDefault()  
            )  

        val categorie =  
            produit.categorie.lowercase(  
                Locale.getDefault()  
            )  

        if (  
            mot.isEmpty() ||  
            nom.contains(mot) ||  
            categorie.contains(mot)  
        ) {  

            ajouterCarteProduit(  
                liste,  
                produit  
            )  

            nombre++  
        }  
    }  

    if (nombre == 0) {  

        liste.addView(  
            texte(  
                "Aucun produit trouvé.",  
                18f  
            ).apply {  

                gravity =  
                    Gravity.CENTER  

                setPadding(  
                    10,  
                    35,  
                    10,  
                    35  
                )  
            }  
        )  
    }  

    setContentView(  
        scroll(root)  
    )  
}  

// ========================================================
// VIE ESPOIR MARKETING
// AJOUT PRODUIT - ADMINISTRATEUR ET VENDEUR
// VERSION CORRIGEE
// ========================================================

private fun sauvegarderBrouillonMedias() {
    val tableau = JSONArray()
    imagesProduit.forEach { tableau.put(it) }
    prefs.edit()
        .putBoolean("brouillon_ajout_actif", true)
        .putString("brouillon_images", tableau.toString())
        .putString("brouillon_video", videoProduit)
        .putString("brouillon_video_miniature", videoMiniatureProduit)
        .apply()
}

private fun afficherAjouterProduit(restaurerBrouillon: Boolean = false) {

    if (!restaurerBrouillon) {
        imagesProduit.clear()
        imageProduit = ""
        videoProduit = ""
        videoMiniatureProduit = ""
        prefs.edit()
            .putBoolean("brouillon_ajout_actif", true)
            .putString("brouillon_nom", "")
            .putString("brouillon_prix", "")
            .putString("brouillon_categorie", "")
            .putString("brouillon_stock", "")
            .putString("brouillon_description", "")
            .putString("brouillon_prix_promo", "")
            .putString("brouillon_marque", "")
            .putString("brouillon_reference", "")
            .putString("brouillon_variantes", "")
            .putString("brouillon_images", "[]")
            .putString("brouillon_video", "")
            .putString("brouillon_video_miniature", "")
            .apply()
    } else {
        imagesProduit.clear()
        try {
            val tableau = JSONArray(prefs.getString("brouillon_images", "[]") ?: "[]")
            for (i in 0 until tableau.length()) {
                tableau.optString(i).takeIf { it.isNotBlank() }?.let { imagesProduit.add(it) }
            }
        } catch (_: Exception) { }
        imageProduit = imagesProduit.lastOrNull() ?: ""
        videoProduit = prefs.getString("brouillon_video", "") ?: ""
        videoMiniatureProduit = prefs.getString("brouillon_video_miniature", "") ?: ""
    }

    val root = layoutBase()
    val densiteFormulaire = resources.displayMetrics.density
    fun dpFormulaire(v: Int) = (v * densiteFormulaire).toInt()

    root.setPadding(dpFormulaire(16), dpFormulaire(12), dpFormulaire(16), dpFormulaire(24))
    root.setBackgroundColor(Color.rgb(246, 248, 246))

    fun sectionShopify(texteSection: String) {
        root.addView(TextView(this).apply {
            text = texteSection
            textSize = 15f
            setTextColor(Color.rgb(0, 76, 32))
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dpFormulaire(2), dpFormulaire(18), dpFormulaire(2), dpFormulaire(7))
        })
    }

    fun styliserChampShopify(champ: EditText) {
        champ.textSize = 15f
        champ.setTextColor(Color.rgb(35, 45, 38))
        champ.setHintTextColor(Color.rgb(125, 135, 128))
        champ.setPadding(dpFormulaire(14), dpFormulaire(13), dpFormulaire(14), dpFormulaire(13))
        champ.background = android.graphics.drawable.GradientDrawable().apply {
            setColor(Color.WHITE)
            cornerRadius = dpFormulaire(12).toFloat()
            setStroke(dpFormulaire(1), Color.rgb(218, 228, 220))
        }
        champ.setSingleLine(champ.minLines <= 1)
        champ.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dpFormulaire(9) }
    }

    val enteteShopify = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dpFormulaire(16), dpFormulaire(15), dpFormulaire(16), dpFormulaire(15))
        background = android.graphics.drawable.GradientDrawable().apply {
            setColor(Color.rgb(0, 76, 32))
            cornerRadius = dpFormulaire(16).toFloat()
        }
    }
    enteteShopify.addView(TextView(this).apply {
        text = "NOUVEAU PRODUIT"
        textSize = 19f
        setTextColor(Color.WHITE)
        typeface = Typeface.DEFAULT_BOLD
    })
    enteteShopify.addView(TextView(this).apply {
        text = "Présentez votre article et préparez sa mise en vente."
        textSize = 13f
        setTextColor(Color.rgb(225, 245, 229))
    })
    root.addView(enteteShopify)
    sectionShopify("1. Informations du produit")

    // ====================================================
    // NOM DU PRODUIT
    // ====================================================

    val champNom = EditText(this).apply {
        hint = "Nom du produit"
        inputType = InputType.TYPE_CLASS_TEXT
    }

    if (restaurerBrouillon) champNom.setText(prefs.getString("brouillon_nom", "") ?: "")
    champNom.addTextChangedListener(object : android.text.TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
            prefs.edit().putString("brouillon_nom", s?.toString() ?: "").apply()
        }
        override fun afterTextChanged(s: android.text.Editable?) {}
    })
    styliserChampShopify(champNom)
    root.addView(champNom)

    // ====================================================
    // PRIX DU PRODUIT
    // ====================================================

    val champPrix = EditText(this).apply {
        hint = "Prix en F CFA"
        inputType = InputType.TYPE_CLASS_NUMBER
    }

    if (restaurerBrouillon) champPrix.setText(prefs.getString("brouillon_prix", "") ?: "")
    champPrix.addTextChangedListener(object : android.text.TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
            prefs.edit().putString("brouillon_prix", s?.toString() ?: "").apply()
        }
        override fun afterTextChanged(s: android.text.Editable?) {}
    })
    styliserChampShopify(champPrix)

    val champPrixPromotionnel = EditText(this).apply {
        hint = "Prix promotionnel (FCFA) – facultatif"
        inputType = InputType.TYPE_CLASS_NUMBER
    }
    if (restaurerBrouillon) champPrixPromotionnel.setText(prefs.getString("brouillon_prix_promo", "") ?: "")
    champPrixPromotionnel.addTextChangedListener(object : android.text.TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
            prefs.edit().putString("brouillon_prix_promo", s?.toString() ?: "").apply()
        }
        override fun afterTextChanged(s: android.text.Editable?) {}
    })
    styliserChampShopify(champPrixPromotionnel)
    root.addView(champPrixPromotionnel)

    // ====================================================
    // CATEGORIE
    // ====================================================

    val champCategorie = EditText(this).apply {
        hint = "Catégorie du produit"
        inputType = InputType.TYPE_CLASS_TEXT
    }

    if (restaurerBrouillon) champCategorie.setText(prefs.getString("brouillon_categorie", "") ?: "")
    champCategorie.addTextChangedListener(object : android.text.TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
            prefs.edit().putString("brouillon_categorie", s?.toString() ?: "").apply()
        }
        override fun afterTextChanged(s: android.text.Editable?) {}
    })
    styliserChampShopify(champCategorie)
    root.addView(champCategorie)
    val champFamille = EditText(this).apply { hint = "Famille du produit (ex. Compléments alimentaires, Parfums, Massage, Électronique)"; inputType = InputType.TYPE_CLASS_TEXT }
    if (restaurerBrouillon) champFamille.setText(prefs.getString("brouillon_famille", "") ?: "")
    champFamille.addTextChangedListener(object : android.text.TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { prefs.edit().putString("brouillon_famille", s?.toString() ?: "").apply() }
        override fun afterTextChanged(s: android.text.Editable?) {}
    })
    styliserChampShopify(champFamille)
    root.addView(champFamille)

    sectionShopify("2. Marque et référence")
    val champMarque = EditText(this).apply {
        hint = "Marque (facultatif)"
        inputType = InputType.TYPE_CLASS_TEXT
    }
    if (restaurerBrouillon) champMarque.setText(prefs.getString("brouillon_marque", "") ?: "")
    champMarque.addTextChangedListener(object : android.text.TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
            prefs.edit().putString("brouillon_marque", s?.toString() ?: "").apply()
        }
        override fun afterTextChanged(s: android.text.Editable?) {}
    })
    styliserChampShopify(champMarque)
    root.addView(champMarque)

    val champReference = EditText(this).apply {
        hint = "Référence / SKU (facultatif)"
        inputType = InputType.TYPE_CLASS_TEXT
    }
    if (restaurerBrouillon) champReference.setText(prefs.getString("brouillon_reference", "") ?: "")
    champReference.addTextChangedListener(object : android.text.TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
            prefs.edit().putString("brouillon_reference", s?.toString() ?: "").apply()
        }
        override fun afterTextChanged(s: android.text.Editable?) {}
    })
    styliserChampShopify(champReference)
    root.addView(champReference)

    // ====================================================
    // STOCK
    // ====================================================

    val champStock = EditText(this).apply {
        hint = "Quantité en stock"
        inputType = InputType.TYPE_CLASS_NUMBER
    }

    if (restaurerBrouillon) champStock.setText(prefs.getString("brouillon_stock", "") ?: "")
    champStock.addTextChangedListener(object : android.text.TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
            prefs.edit().putString("brouillon_stock", s?.toString() ?: "").apply()
        }
        override fun afterTextChanged(s: android.text.Editable?) {}
    })
    sectionShopify("3. Stock et description")
    styliserChampShopify(champStock)
    root.addView(champStock)

    // ====================================================
    // DESCRIPTION
    // ====================================================

    val champDescription = EditText(this).apply {
        hint = "Description du produit"
        minLines = 3
        inputType =
            InputType.TYPE_CLASS_TEXT or
            InputType.TYPE_TEXT_FLAG_MULTI_LINE
    }

    if (restaurerBrouillon) champDescription.setText(prefs.getString("brouillon_description", "") ?: "")
    champDescription.addTextChangedListener(object : android.text.TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
            prefs.edit().putString("brouillon_description", s?.toString() ?: "").apply()
        }
        override fun afterTextChanged(s: android.text.Editable?) {}
    })
    styliserChampShopify(champDescription)
    root.addView(champDescription)

    val champVariantes = EditText(this).apply {
        hint = "Variantes facultatives : taille, couleur, format..."
        minLines = 2
        gravity = Gravity.TOP
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
    }
    if (restaurerBrouillon) champVariantes.setText(prefs.getString("brouillon_variantes", "") ?: "")
    champVariantes.addTextChangedListener(object : android.text.TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
            prefs.edit().putString("brouillon_variantes", s?.toString() ?: "").apply()
        }
        override fun afterTextChanged(s: android.text.Editable?) {}
    })
    styliserChampShopify(champVariantes)
    champVariantes.minLines = 2
    root.addView(champVariantes)

    sectionShopify("4. Photos et vidéo")
    root.addView(titre("Ajoutez des photos du produit. La vidéo sera visible dans sa galerie."))
    root.addView(boutonVert("📷 Prendre une photo") { ouvrirCamera() })
    root.addView(boutonVert("🖼️ Choisir une ou plusieurs photos") { ouvrirGalerieMultiple() })
    galeriePhotos = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    root.addView(galeriePhotos)
    if (restaurerBrouillon) imagesProduit.forEach { chemin -> ajouterImageProduit(chemin) }
    root.addView(boutonVert("🎥 Filmer le produit") { filmerProduit() })
    root.addView(boutonVert("🎬 Choisir une vidéo du téléphone") { choisirVideoProduit() })
    mediaStatusView = TextView(this).apply {
        text = "Aucune photo ni vidéo sélectionnée"
        textSize = 13f
        setTextColor(TEXTE)
        setPadding(8, 8, 8, 12)
    }
    root.addView(mediaStatusView)

    // ====================================================
    // BOUTON ENREGISTRER LE PRODUIT
    // ====================================================

    root.addView(
        boutonVert("Enregistrer le produit") {

            // ============================================
            // RECUPERATION DES INFORMATIONS
            // ============================================

            val nomProduit =
                champNom.text.toString().trim()

            // PRIX EN STRING : CORRECTION LONG / STRING
            val prixProduit =
                champPrix.text.toString().trim()

            val categorieProduit =
                champCategorie.text.toString().trim()
            val familleProduit = champFamille.text.toString().trim()

            val stockProduit =
                champStock.text.toString()
                    .trim()
                    .toIntOrNull()

            val descriptionProduit =
                champDescription.text.toString().trim()

            // ============================================
            // VERIFICATION DU NOM
            // ============================================

            if (nomProduit.isEmpty()) {
                toast("Saisissez le nom du produit")
                return@boutonVert
            }

            // ============================================
            // VERIFICATION DU PRIX
            // ============================================

            if ((prixProduit.toLongOrNull() ?: 0L) <= 0L) {
                toast("Saisissez un prix valide")
                return@boutonVert
            }

            val prixPromoSaisi = champPrixPromotionnel.text.toString().trim()
            if (prixPromoSaisi.isNotEmpty() &&
                ((prixPromoSaisi.toLongOrNull() ?: 0L) <= 0L ||
                 prixPromoSaisi.toLong() >= prixProduit.toLong())
            ) {
                toast("Le prix promotionnel doit être inférieur au prix normal")
                return@boutonVert
            }

            // ============================================
            // VERIFICATION DU STOCK
            // ============================================

            if (stockProduit == null || stockProduit < 0) {
                toast("Saisissez un stock valide")
                return@boutonVert
            }

            // ============================================
            // IDENTIFICATION FIREBASE
            // ============================================

            val compteVendeur = compteActuel()

            val utilisateurFirebase =
                FirebaseAuth.getInstance().currentUser

            if (utilisateurFirebase == null) {
                toast("Veuillez vous connecter")
                afficherConnexion()
                return@boutonVert
            }

            val uidVendeur = utilisateurFirebase.uid

            // ============================================
            // ADMINISTRATEUR OU VENDEUR
            // ============================================

            val estAdmin = adminConnecte

            val nomVendeur = if (estAdmin) {
                "Administration Vie Espoir Marketing"
            } else {
                compteVendeur?.nom ?: ""
            }

            val nomEntreprise = if (estAdmin) {
                "Vie Espoir Marketing"
            } else {
                compteVendeur?.entreprise ?: ""
            }

            // ============================================
            // CREATION DU PRODUIT
            // ============================================

            val nouveauProduit = Produit(
                nom = nomProduit,
                prix = prixProduit,
                categorie = categorieProduit.ifEmpty {
                    "Autres"
                },
                stock = stockProduit,
                description = descriptionProduit,
                images = imagesProduit.toMutableList(),
                vendeur = nomVendeur,
                entreprise = nomEntreprise,
                vendeurId = uidVendeur,
                prixPromotionnel = champPrixPromotionnel.text.toString().trim(),
                marque = champMarque.text.toString().trim(),
                reference = champReference.text.toString().trim(),
                variantes = champVariantes.text.toString().trim(),
                famille = familleProduit.ifEmpty { categorieProduit }
            )

            // Envoyer les photos puis enregistrer dans Firestore.
            // Ne pas annoncer la réussite ni quitter le formulaire avant confirmation.
            toast("Enregistrement du produit en cours...")

            Thread {
                try {
                    val imagesEnLigne = mutableListOf<String>()
                    for (image in nouveauProduit.images.toList()) {
                        val url = if (image.startsWith("https://") || image.startsWith("http://")) image
                            else envoyerPhotoCloudinary(image)
                        if (url.isBlank()) throw Exception("Une photo n'a pas pu être envoyée")
                        imagesEnLigne.add(url)
                    }

                    val videoEnLigne = if (videoProduit.isNotBlank()) {
                        if (videoProduit.startsWith("https://") || videoProduit.startsWith("http://")) videoProduit
                        else envoyerVideoCloudinary(videoProduit)
                    } else ""

                    val miniatureEnLigne = if (videoMiniatureProduit.isNotBlank()) {
                        if (videoMiniatureProduit.startsWith("https://") || videoMiniatureProduit.startsWith("http://")) videoMiniatureProduit
                        else envoyerPhotoCloudinary(videoMiniatureProduit)
                    } else ""

                    val donnees = hashMapOf<String, Any>(
                        "id" to nouveauProduit.id,
                        "nom" to nouveauProduit.nom,
                        "prix" to nouveauProduit.prix,
                        "prixPromotionnel" to nouveauProduit.prixPromotionnel,
                        "marque" to nouveauProduit.marque,
                        "reference" to nouveauProduit.reference,
                        "variantes" to nouveauProduit.variantes,
                        "categorie" to nouveauProduit.categorie,
                        "stock" to nouveauProduit.stock,
                        "description" to nouveauProduit.description,
                        "images" to imagesEnLigne,
                        "videoUrl" to videoEnLigne,
                        "videoMiniature" to miniatureEnLigne,
                        "vendeur" to nouveauProduit.vendeur,
                        "entreprise" to nouveauProduit.entreprise,
                        "vendeurId" to nouveauProduit.vendeurId,
                        "actif" to (nouveauProduit.stock > 0),
                        "disponible" to (nouveauProduit.stock > 0)
                    )

                    runOnUiThread {
                        db.collection("Produits").document(nouveauProduit.id).set(donnees)
                            .addOnSuccessListener {
                                nouveauProduit.images.clear()
                                nouveauProduit.images.addAll(imagesEnLigne)
                                nouveauProduit.videoUrl = videoEnLigne
                                nouveauProduit.videoMiniature = miniatureEnLigne
                                nouveauProduit.actif = nouveauProduit.stock > 0
                                produits.add(nouveauProduit)
                                sauvegarderProduitsLocalement()
                                enregistrerEvenement("Nouveau produit ajouté : $nomProduit")
                                imagesProduit.clear()
                                imageProduit = ""
                                videoProduit = ""
                                mediaStatusView = null
                                prefs.edit().remove("brouillon_ajout_actif").apply()
                                toast("Produit enregistré et publié avec succès")
                                afficherEnRemplacantEcran {
                                    if (estAdmin) afficherAdministration()
                                    else afficherMesProduitsVendeur()
                                }
                            }
                            .addOnFailureListener { erreur ->
                                toast("Enregistrement Firebase impossible : " + erreur.localizedMessage)
                            }
                    }
                } catch (erreur: Exception) {
                    runOnUiThread {
                        toast("Échec de l'envoi : " + erreur.localizedMessage)
                    }
                }
            }.start()
        }
    )

    // ====================================================
    // AFFICHAGE DU FORMULAIRE
    // ====================================================

    setContentView(
        scroll(root)
    )
}

// ========================================================
// FIN AJOUT PRODUIT
// ========================================================


// ========================================================  
// MODIFIER PRODUIT  
// ========================================================  

private fun afficherModifierProduit(  
    produit: Produit  
) {  

    val compte =  
        compteActuel()  

    if (  
        compte == null ||  
        compte.type != "VENDEUR"  
    ) {  

        toast(  
            "Accès vendeur requis"  
        )  

        return  
    }  

    val root =  
        layoutBase()  

    root.addView(  
        titre(  
            "✏️ Modifier le produit"  
        )  
    )  

    val nom =  
        EditText(this).apply {  

            hint =  
                "Nom"  

            setText(  
                produit.nom  
            )  
        }  

    val prix =  
        EditText(this).apply {  

            hint =  
                "Prix"  

            setText(  
                produit.prix  
            )  

            inputType =  
                InputType.TYPE_CLASS_NUMBER  
        }  

    val categorie =  
        EditText(this).apply {  

            hint =  
                "Catégorie"  

            setText(  
                produit.categorie  
            )  
        }  

    val famille = EditText(this).apply {
        hint = "Famille du produit (ex. Compléments alimentaires, Parfums, Massage, Électronique)"
        setText(produit.famille.ifEmpty { produit.categorie })
    }

    val stock =  
        EditText(this).apply {  

            hint =  
                "Stock"  

            setText(  
                produit.stock.toString()  
            )  

            inputType =  
                InputType.TYPE_CLASS_NUMBER  
        }  

    val description =  
        EditText(this).apply {  

            hint =  
                "Description"  

            setText(  
                produit.description  
            )  

            minLines = 3  

            gravity =  
                Gravity.TOP  
        }  

    val prixPromotionnel = EditText(this).apply {
        hint = "Prix promotionnel (facultatif)"
        setText(produit.prixPromotionnel)
        inputType = InputType.TYPE_CLASS_NUMBER
    }
    val marque = EditText(this).apply {
        hint = "Marque"
        setText(produit.marque)
    }
    val reference = EditText(this).apply {
        hint = "Référence / SKU"
        setText(produit.reference)
    }
    val variantes = EditText(this).apply {
        hint = "Variantes : taille, couleur, format..."
        setText(produit.variantes)
        minLines = 2
        gravity = Gravity.TOP
    }

    root.addView(nom)
    root.addView(prix)
    root.addView(prixPromotionnel)
    root.addView(categorie)
    root.addView(famille)
    root.addView(marque)
    root.addView(reference)
    root.addView(stock)
    root.addView(description)
    root.addView(variantes)  

    root.addView(  
        boutonVert(  
            "💾 Enregistrer"  
        ) {  

            val nouveauNom =  
                nom.text  
                    .toString()  
                    .trim()  

            val nouveauPrix =  
                prix.text  
                    .toString()  
                    .trim()  

            if (  
                nouveauNom.isEmpty()  
            ) {  

                toast(  
                    "Le nom est obligatoire"  
                )  

                return@boutonVert  
            }  

            if (  
                nouveauPrix.toIntOrNull() == null  
            ) {  

                toast(  
                    "Prix invalide"  
                )  

                return@boutonVert  
            }  

            val categorieNouvelle = categorie.text.toString().trim().ifEmpty { "Autres" }
            val familleNouvelle = famille.text.toString().trim().ifEmpty { categorieNouvelle }
            val stockNouveau = stock.text.toString().toIntOrNull() ?: 0
            val descriptionNouvelle = description.text.toString().trim()
            val prixPromoNouveau = prixPromotionnel.text.toString().trim()
            val marqueNouvelle = marque.text.toString().trim()
            val referenceNouvelle = reference.text.toString().trim()
            val variantesNouvelles = variantes.text.toString().trim()
            if (prixPromoNouveau.isNotEmpty() && (prixPromoNouveau.toIntOrNull() == null || prixPromoNouveau.toInt() >= nouveauPrix.toInt())) {
                toast("Le prix promotionnel doit être inférieur au prix normal")
                return@boutonVert
            }
            val donneesProduit = hashMapOf<String, Any>(
                "id" to produit.id,
                "nom" to nouveauNom,
                "prix" to nouveauPrix,
                "categorie" to categorieNouvelle,
                "famille" to familleNouvelle,
                "stock" to stockNouveau,
                "description" to descriptionNouvelle,
                "prixPromotionnel" to prixPromoNouveau,
                "marque" to marqueNouvelle,
                "reference" to referenceNouvelle,
                "variantes" to variantesNouvelles,
                "images" to produit.images.toList(),
                "vendeur" to produit.vendeur,
                "entreprise" to produit.entreprise,
                "vendeurId" to produit.vendeurId,
                "actif" to (stockNouveau > 0),
                "disponible" to (stockNouveau > 0),
                "videoUrl" to produit.videoUrl,
                "videoMiniature" to produit.videoMiniature
            )

            toast("Enregistrement des modifications...")
            db.collection("Produits").document(produit.id)
                .set(donneesProduit, SetOptions.merge())
                .addOnSuccessListener {
                    produit.nom = nouveauNom
                    produit.prix = nouveauPrix
                    produit.categorie = categorieNouvelle
                    produit.famille = familleNouvelle
                    produit.stock = stockNouveau
                    produit.description = descriptionNouvelle
                    produit.prixPromotionnel = prixPromoNouveau
                    produit.marque = marqueNouvelle
                    produit.reference = referenceNouvelle
                    produit.variantes = variantesNouvelles
                    produit.actif = stockNouveau > 0
                    sauvegarderProduitsLocalement()
                    enregistrerEvenement("Produit modifié : ${produit.nom}")
                    toast("Produit modifié et enregistré")
                    afficherEnRemplacantEcran { afficherMesProduitsVendeur() }
                }
                .addOnFailureListener { erreur ->
                    toast("Modification non enregistrée : " + erreur.localizedMessage)
                }
        }  
    )  

    root.addView(  
        bouton(  
            "❌ Supprimer le produit"  
        ) {  

            AlertDialog.Builder(this)  
                .setTitle(  
                    "Supprimer"  
                )  
                .setMessage(  
                    "Supprimer ${produit.nom} ?"  
                )  
                .setNegativeButton(  
                    "Annuler",  
                    null  
                )  
                .setPositiveButton(  
                    "Supprimer"  
                ) { _, _ ->  

                    db.collection("Produits").document(produit.id)
                        .delete()
                        .addOnSuccessListener {
                            produits.removeAll { it.id == produit.id }
                            sauvegarderProduitsLocalement()
                            enregistrerEvenement("Produit supprimé : ${produit.nom}")
                            toast("Produit supprimé définitivement")
                            afficherEnRemplacantEcran { afficherMesProduitsVendeur() }
                        }
                        .addOnFailureListener { erreur ->
                            toast("Suppression non effectuée : " + erreur.localizedMessage)
                        }
                }  
                .show()  
        }  
    )  

    setContentView(  
        scroll(root)  
    )  
}  

// ========================================================  
// CAMERA  
// ========================================================  

private fun ouvrirCamera() {  

    if (  
        android.os.Build.VERSION.SDK_INT >= 23 &&  
        checkSelfPermission(  
            Manifest.permission.CAMERA  
        ) != PackageManager.PERMISSION_GRANTED  
    ) {  

        requestPermissions(  
            arrayOf(  
                Manifest.permission.CAMERA  
            ),  
            CAMERA_REQUEST  
        )  

        return  
    }  

    try {  

        val intent =  
            Intent(  
                MediaStore.ACTION_IMAGE_CAPTURE  
            )  

        startActivityForResult(  
            intent,  
            CAMERA_REQUEST  
        )  

    } catch (_: Exception) {  

        toast(  
            "Impossible d'ouvrir la caméra"  
        )  
    }  
}  

// ========================================================  
// GALERIE  
// ========================================================  

private fun ouvrirGalerieMultiple() {  

    try {  

        val intent =  
            Intent(  
                Intent.ACTION_OPEN_DOCUMENT  
            ).apply {  

                type =  
                    "image/*"  

                putExtra(  
                    Intent.EXTRA_ALLOW_MULTIPLE,  
                    true  
                )  

                addCategory(  
                    Intent.CATEGORY_OPENABLE  
                )  
            }  

        startActivityForResult(  
            intent,  
            MULTI_GALLERY_REQUEST  
        )  

    } catch (_: Exception) {  

        toast(  
            "Impossible d'ouvrir la galerie"  
        )  
    }  
}  

// ========================================================  
// PERMISSION  
// ========================================================  

override fun onRequestPermissionsResult(  
    requestCode: Int,  
    permissions: Array<out String>,  
    grantResults: IntArray  
) {  

    super.onRequestPermissionsResult(  
        requestCode,  
        permissions,  
        grantResults  
    )  

    if (  
        requestCode ==  
        CAMERA_REQUEST &&  
        grantResults.isNotEmpty() &&  
        grantResults[0] ==  
        PackageManager.PERMISSION_GRANTED  
    ) {  

        ouvrirCamera()  
    }  
}  

// ========================================================  
 // RESULTAT PHOTO : GALERIE ET CAMERA
 // ========================================================



// ========================================================
// AJOUTER UNE IMAGE A LA GALERIE DU FORMULAIRE
// ========================================================

private fun ajouterImageProduit(chemin: String) {
    if (chemin.isBlank()) return

    if (!imagesProduit.contains(chemin)) {
        imagesProduit.add(chemin)
    }
    sauvegarderBrouillonMedias()

    if (::galeriePhotos.isInitialized) {
        val image = ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                75,
                75
            ).apply {
                setMargins(4, 4, 4, 4)
            }

            scaleType = ImageView.ScaleType.CENTER_CROP
            contentDescription = "Photo du produit"

            chargerImageProduit(this, chemin)
        }

        galeriePhotos.addView(image)
    }
}


// ========================================================
// SAUVEGARDER UNE PHOTO PRISE AVEC LA CAMERA
// ========================================================

private fun mettreAJourStatutMedias() {
    val photos = imagesProduit.size
    val video = if (videoProduit.isNotBlank()) " • 1 vidéo sélectionnée" else ""
    mediaStatusView?.text = "$photos photo(s) sélectionnée(s)$video"
}

private fun sauvegarderBitmap(bitmap: Bitmap): String {
    val fichier = File(
        filesDir,
        "produit_${System.currentTimeMillis()}.jpg"
    )

    FileOutputStream(fichier).use { sortie ->
        if (!bitmap.compress(
                Bitmap.CompressFormat.JPEG,
                90,
                sortie
            )
        ) {
            throw Exception("Échec de compression de la photo")
        }
    }

    return Uri.fromFile(fichier).toString()
}


// ========================================================
// ENVOYER UNE PHOTO VERS CLOUDINARY
// Exécuter cette fonction sur un thread d'arrière-plan.
// ========================================================

private fun envoyerPhotoCloudinary(chemin: String): String {
    val uri = Uri.parse(chemin)

    val boundary = "----VieEspoir${System.currentTimeMillis()}"
    val nomFichier = "photo_${System.currentTimeMillis()}.jpg"

    val connexion = URL(
        "https://api.cloudinary.com/v1_1/wxpenkfy/image/upload"
    ).openConnection() as HttpURLConnection

    try {
        connexion.requestMethod = "POST"
        connexion.doOutput = true
        connexion.connectTimeout = 30000
        connexion.readTimeout = 60000

        connexion.setRequestProperty(
            "Content-Type",
            "multipart/form-data; boundary=$boundary"
        )

        connexion.outputStream.use { sortie ->

            fun ecrireTexte(texte: String) {
                sortie.write(texte.toByteArray(Charsets.UTF_8))
            }

            ecrireTexte("--$boundary\r\n")
            ecrireTexte(
                "Content-Disposition: form-data; name=\"upload_preset\"\r\n\r\n"
            )
            ecrireTexte("vie_espoir_products\r\n")

            ecrireTexte("--$boundary\r\n")
            ecrireTexte(
                "Content-Disposition: form-data; name=\"file\"; filename=\"$nomFichier\"\r\n"
            )
            ecrireTexte(
                "Content-Type: image/jpeg\r\n\r\n"
            )

            val entree = when (uri.scheme) {
                "content" -> contentResolver.openInputStream(uri)

                "file" -> {
                    val fichier = File(uri.path ?: "")
                    if (fichier.exists()) fichier.inputStream() else null
                }

                else -> {
                    val fichier = File(chemin)
                    if (fichier.exists()) fichier.inputStream() else null
                }
            } ?: throw Exception(
                "Photo inaccessible : $chemin"
            )

            entree.use {
                it.copyTo(sortie)
            }

            ecrireTexte("\r\n--$boundary--\r\n")
        }

        val code = connexion.responseCode

        val fluxReponse = if (code in 200..299) {
            connexion.inputStream
        } else {
            connexion.errorStream
        } ?: throw Exception("Réponse Cloudinary vide : HTTP $code")

        val reponse = fluxReponse.bufferedReader().use {
            it.readText()
        }

        if (code !in 200..299) {
            throw Exception("Cloudinary HTTP $code : $reponse")
        }

        val json = org.json.JSONObject(reponse)
        val url = json.optString("secure_url")

        if (!url.startsWith("https://")) {
            throw Exception("URL Cloudinary invalide")
        }

        return url

    } finally {
        connexion.disconnect()
    }
}


// ========================================================
// ENVOYER UNE VIDEO VERS CLOUDINARY
// ========================================================

private fun envoyerVideoCloudinary(chemin: String): String {
    val uri = Uri.parse(chemin)
    val boundary = "----VieEspoirVideo" + System.currentTimeMillis()
    val connexion = URL(
        "https://api.cloudinary.com/v1_1/wxpenkfy/video/upload"
    ).openConnection() as HttpURLConnection

    try {
        connexion.requestMethod = "POST"
        connexion.doOutput = true
        connexion.connectTimeout = 30000
        connexion.readTimeout = 120000
        connexion.setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")

        connexion.outputStream.use { sortie ->
            fun ecrire(texte: String) {
                sortie.write(texte.toByteArray(Charsets.UTF_8))
            }
            ecrire("--$boundary\r\n")
            ecrire("Content-Disposition: form-data; name=\"upload_preset\"\r\n\r\n")
            ecrire("vie_espoir_products\r\n")
            ecrire("--$boundary\r\n")
            ecrire("Content-Disposition: form-data; name=\"file\"; filename=\"presentation.mp4\"\r\n")
            ecrire("Content-Type: video/mp4\r\n\r\n")
            val entree = when (uri.scheme) {
                "content" -> contentResolver.openInputStream(uri)
                "file" -> File(uri.path ?: "").takeIf { it.exists() }?.inputStream()
                else -> File(chemin).takeIf { it.exists() }?.inputStream()
            } ?: throw Exception("Vidéo inaccessible")
            entree.use { it.copyTo(sortie) }
            ecrire("\r\n--$boundary--\r\n")
        }

        val code = connexion.responseCode
        val flux = if (code in 200..299) connexion.inputStream else connexion.errorStream
        val reponse = flux?.bufferedReader()?.use { it.readText() }
            ?: throw Exception("Réponse Cloudinary vide : HTTP $code")
        if (code !in 200..299) throw Exception("Cloudinary HTTP $code : $reponse")
        val url = org.json.JSONObject(reponse).optString("secure_url")
        if (!url.startsWith("https://")) throw Exception("URL vidéo Cloudinary invalide")
        return url
    } finally {
        connexion.disconnect()
    }
}


// ========================================================
// CHARGER UNE IMAGE LOCALE OU HEBERGEE EN LIGNE
// ========================================================

private fun chargerImageProduit(
    imageView: ImageView,
    chemin: String
) {
    val source = chemin.trim()
    imageView.tag = source

    if (source.isBlank()) {
        imageView.setImageResource(android.R.drawable.ic_menu_gallery)
        return
    }

    imageView.setImageResource(android.R.drawable.ic_menu_gallery)

    Thread {
        var bitmap: Bitmap? = null
        var derniereErreur: Exception? = null

        // Les liens d'images hébergées peuvent répondre lentement ou rediriger.
        // On réessaie deux fois avant d'afficher le visuel de remplacement.
        for (tentative in 0..2) {
            var connexion: HttpURLConnection? = null
            try {
                bitmap = if (
                    source.startsWith("https://", ignoreCase = true) ||
                    source.startsWith("http://", ignoreCase = true)
                ) {
                    connexion = (URL(source).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 25000
                        readTimeout = 30000
                        instanceFollowRedirects = true
                        useCaches = true
                        setRequestProperty("User-Agent", "VieEspoirMarketing/1.6 Android")
                        setRequestProperty("Accept", "image/avif,image/webp,image/apng,image/*,*/*;q=0.8")
                    }

                    val code = connexion.responseCode
                    if (code !in 200..299) {
                        throw Exception("Erreur HTTP $code")
                    }

                    connexion.inputStream.use { entree ->
                        BitmapFactory.decodeStream(entree)
                    } ?: throw Exception("Image illisible")
                } else {
                    val uri = Uri.parse(source)
                    when (uri.scheme) {
                        "content" -> contentResolver.openInputStream(uri)?.use {
                            BitmapFactory.decodeStream(it)
                        }
                        "file" -> {
                            val fichier = File(uri.path ?: "")
                            if (fichier.exists()) BitmapFactory.decodeFile(fichier.absolutePath) else null
                        }
                        else -> {
                            val fichier = File(source)
                            if (fichier.exists()) BitmapFactory.decodeFile(fichier.absolutePath) else null
                        }
                    } ?: throw Exception("Fichier image introuvable ou inaccessible")
                }
                if (bitmap != null) break
            } catch (e: Exception) {
                derniereErreur = e
                if (tentative < 2) {
                    try { Thread.sleep(450L * (tentative + 1)) } catch (_: InterruptedException) {}
                }
            } finally {
                connexion?.disconnect()
            }
        }

        val imageChargee = bitmap
        if (imageChargee == null) {
            android.util.Log.e("IMAGE_PRODUIT", "Impossible de charger : $source", derniereErreur)
        }

        runOnUiThread {
            if (imageView.tag == source) {
                if (imageChargee != null) {
                    imageView.setImageBitmap(imageChargee)
                } else {
                    imageView.setImageResource(android.R.drawable.ic_menu_gallery)
                }
            }
        }
    }.start()
}

// ========================================================  
// MENU  
// ========================================================  

private fun afficherMenu() {  

    val compte =  
        compteActuel()  

    val choix =  
        ArrayList<String>()  

    choix.add(  
        "🏠 Accueil"  
    )  

    choix.add(  
        "🛍️ Produits"  
    )  

    choix.add(  
        "🛒 Mon panier"  
    )  

    // Un seul accès regroupe la connexion, la création et le profil.
    // Cela évite de répéter "Créer un compte", "Se connecter" et "Mon compte".


    if (compte != null && compte.type.equals("VENDEUR", ignoreCase = true)) {

        choix.add(  
            "👨‍💼 Espace vendeur"  
        )  

        choix.add(  
            "➕ Ajouter un produit"  
        )  

        choix.add(  
            "📦 Mes commandes"  
        )  

        choix.add(  
            "📊 Tableau de bord"  
        )  

        choix.add(  
            "📦 Gestion du stock"  
        )  

        choix.add(  
            "💎 Abonnement"  
        )  
    }  

    if (compte != null && compte.type.equals("LIVREUR", ignoreCase = true)) {
        choix.add("🚚 Espace livreur")
    }

  

    choix.add(  
        "📞 Contact / WhatsApp"  
    )

    choix.add(  
        "📞 Appels audio et vidéo"  
    )  

    choix.add(  
        "📤 Partager l'application"  
    )  

    choix.add(  
        "🔐 Administration"  
    )  

    choix.add(  
        "🚪 Quitter"  
    )  

    AlertDialog.Builder(this)  
        .setTitle(  
            "☰ VIE ESPOIR MARKETING"  
        )  
        .setItems(  
            choix.toTypedArray()  
        ) { _, position ->  

            when (  
                choix[position]  
            ) {  

                "🏠 Accueil" ->  
                    afficherAccueil()  

                "🛍️ Produits" ->  
                    afficherProduits("")  

                "🛒 Mon panier" ->  
                    afficherPanier()  



                "👨‍💼 Espace vendeur" ->
                    afficherEspaceVendeur()

                "🚚 Espace livreur" ->
                    afficherEspaceLivreur()  

                "➕ Ajouter un produit" ->  
                    afficherAjouterProduit()  

                "📦 Mes commandes" ->  
                    afficherCommandes()  

                "📊 Tableau de bord" ->  
                    afficherTableauDeBord()  

                "📦 Gestion du stock" ->  
                    afficherStock()  

                "💎 Abonnement" ->  
                    afficherAbonnement()  

  

                "📞 Contact / WhatsApp" ->  
                    afficherContact()

                "📞 Appels audio et vidéo" -> {
                    if (FirebaseAuth.getInstance().currentUser == null) {
                        toast("Connectez-vous avant d’utiliser les appels")
                        afficherConnexion()
                    } else {
                        startActivity(Intent(this, AppelActivity::class.java))
                    }
                }  

                "📤 Partager l'application" ->  
                    partagerApplication()  

                "🔐 Administration" ->  
                    afficherConnexionAdmin()  

                               "🚪 Quitter" ->
                    confirmerQuitter()
            }
        }
        .show()
}
  // ========================================================
// VIE ESPOIR MARKETING
// CREATION DE COMPTE ET CONNEXION FIREBASE
// VERSION CORRIGEE
// ========================================================


// ========================================================
// 1 - CHOIX DU TYPE DE COMPTE
// ========================================================

private fun afficherCreationCompte() {

    val root = layoutBase()

    root.addView(
        titre("🦁 VIE ESPOIR MARKETING")
    )

    root.addView(
        texte(
            "Bienvenue ! Choisissez votre type de compte.",
            17f,
            VERT
        )
    )

    root.addView(
        boutonVert("👤 Créer un compte client") {
            afficherFormulaireInscription("client")
        }
    )

    root.addView(
        boutonVert("🏪 Créer un compte vendeur") {
            afficherFormulaireInscription("vendeur")
        }
    )

    root.addView(
        boutonVert("🚚 Créer un compte livreur") {
            afficherFormulaireInscription("livreur")
        }
    )

    root.addView(
        bouton("🔐 J'ai déjà un compte") {
            afficherConnexion()
        }
    )

    setContentView(scroll(root))
}


// ========================================================
// 2 - FORMULAIRE D'INSCRIPTION
// ========================================================

private fun afficherFormulaireInscription(role: String) {

    if (role != "client" && role != "vendeur" && role != "livreur") {
        toast("Type de compte invalide")
        return
    }

    val root = layoutBase()

    val estVendeur = role == "vendeur"
    val estLivreur = role == "livreur"

    root.addView(
        titre(
            if (estVendeur) {
                "🏪 Inscription vendeur"
            } else if (estLivreur) {
                "🚚 Inscription livreur"
            } else {
                "👤 Inscription client"
            }
        )
    )

    // ====================================================
    // INFORMATIONS PERSONNELLES
    // ====================================================

    val nom = EditText(this).apply {
        hint = "Nom complet"
    }

    val entreprise = EditText(this).apply {
        hint = "Nom de l'entreprise / boutique"
    }

    val telephone = EditText(this).apply {
        hint = "Téléphone"
        inputType = InputType.TYPE_CLASS_PHONE
    }

    // L'adresse e-mail est obligatoire uniquement pour les vendeurs.
    // Elle sert aux informations et au suivi du compte vendeur.
    val emailVendeur = EditText(this).apply {
        hint = "Adresse e-mail (obligatoire pour le vendeur)"
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
        setSingleLine(true)
    }

    // Adresse physique détaillée, enregistrée séparément de l'e-mail.
    val pays = EditText(this).apply {
        hint = "Pays"
        setText("Côte d'Ivoire")
        setSingleLine(true)
    }
    val ville = EditText(this).apply {
        hint = "Ville"
        setSingleLine(true)
    }
    val commune = EditText(this).apply {
        hint = "Commune"
        setSingleLine(true)
    }
    val quartier = EditText(this).apply {
        hint = "Quartier"
        setSingleLine(true)
    }
    val adressePrecise = EditText(this).apply {
        hint = "Adresse précise / repère (rue, secteur, près de...)"
    }

    val password = EditText(this).apply {
        hint = "Mot de passe"

        inputType =
            InputType.TYPE_CLASS_TEXT or
            InputType.TYPE_TEXT_VARIATION_PASSWORD
    }

    val confirmation = EditText(this).apply {
        hint = "Confirmer le mot de passe"

        inputType =
            InputType.TYPE_CLASS_TEXT or
            InputType.TYPE_TEXT_VARIATION_PASSWORD
    }

    // ====================================================
    // AFFICHAGE DES CHAMPS
    // ====================================================

    root.addView(nom)

    if (estVendeur) {
        root.addView(entreprise)
    }

    // Le vendeur doit fournir un e-mail. Client et livreur n'en ont pas besoin.
    if (estVendeur) {
        root.addView(emailVendeur)
    }
    root.addView(telephone)
    root.addView(pays)
    root.addView(ville)
    root.addView(commune)
    root.addView(quartier)
    root.addView(adressePrecise)
    root.addView(password)
    root.addView(confirmation)

    // ====================================================
    // ABONNEMENT VENDEUR
    // ====================================================

    if (estVendeur) {

        root.addView(
            texte(
                "Abonnement vendeur : 5 000 F CFA/mois.",
                16f,
                VERT
            )
        )
    }

    // ====================================================
    // PROTECTION CONTRE LES DOUBLES CLICS
    // ====================================================

    var inscriptionEnCours = false

    // ====================================================
    // BOUTON CREER MON COMPTE
    // ====================================================

    val boutonInscription = boutonVert(
        "✅ Créer mon compte"
    ) {

        if (inscriptionEnCours) {
            return@boutonVert
        }

        val n = nom.text.toString().trim()
        val ent = entreprise.text.toString().trim()
        val e = if (estVendeur) emailVendeur.text.toString().trim() else ""
        val tel = telephone.text.toString().trim()
        val p = pays.text.toString().trim()
        val v = ville.text.toString().trim()
        val com = commune.text.toString().trim()
        val q = quartier.text.toString().trim()
        val ap = adressePrecise.text.toString().trim()
        val a = listOf(p, v, com, q, ap).filter { it.isNotEmpty() }.joinToString(", ")
        val mdp = password.text.toString()
        val confirmationMdp = confirmation.text.toString()

        // ================================================
        // VERIFICATION DES INFORMATIONS
        // ================================================

        if (
            n.isEmpty() ||
            tel.isEmpty() ||
            p.isEmpty() ||
            v.isEmpty() ||
            com.isEmpty() ||
            q.isEmpty() ||
            ap.isEmpty() ||
            mdp.isEmpty() ||
            (estVendeur && (ent.isEmpty() || e.isEmpty()))
        ) {
            toast(
                if (estVendeur) {
                    "Le nom, la boutique, l'e-mail, le téléphone, l'adresse et le mot de passe sont obligatoires"
                } else {
                    "Le nom, le téléphone, l'adresse et le mot de passe sont obligatoires"
                }
            )
            return@boutonVert
        }

        if (estVendeur && !android.util.Patterns.EMAIL_ADDRESS.matcher(e).matches()) {
            toast("Entrez une adresse e-mail valide pour votre compte vendeur")
            return@boutonVert
        }

        // La connexion se fait avec le téléphone et le mot de passe.
        // Firebase Auth utilise un identifiant technique invisible à l'utilisateur.
        val numeroNormalise = tel.filter { it.isDigit() }
        if (numeroNormalise.length < 8) {
            toast("Entrez un numéro de téléphone valide")
            return@boutonVert
        }
        val emailAuthentification =
            "tel${numeroNormalise}@compte.vieespoir.com"

        if (mdp.length < 6) {

            toast(
                "Le mot de passe doit contenir au moins 6 caractères"
            )

            return@boutonVert
        }

        if (mdp != confirmationMdp) {

            toast("Les mots de passe sont différents")
            return@boutonVert
        }

        // ================================================
        // CREATION OU REPRISE D'UN COMPTE FIREBASE EXISTANT
        // ================================================

        inscriptionEnCours = true
        toast("Création du compte en cours...")

        val auth = FirebaseAuth.getInstance()
        val emailAuth = emailAuthentification

        fun enregistrerProfil(uid: String) {
            val donnees = hashMapOf<String, Any>(
                "id" to uid,
                "nom" to n,
                "entreprise" to if (estVendeur) ent else "",
                "email" to e,
                "telephone" to tel,
                "adresse" to a,
                "pays" to p,
                "ville" to v,
                "commune" to com,
                "quartier" to q,
                "adressePrecise" to ap,
                "role" to role,
                "type" to role.uppercase(),
                "dateCreation" to System.currentTimeMillis(),
                "valide" to !(estVendeur || estLivreur),
                "abonnementActif" to false,
                "dateDebutAbonnement" to 0L,
                "dateFinAbonnement" to 0L,
                "formuleAbonnement" to 0,
                "disponible" to false,
                "enMission" to false
            )

            db.collection("Comptes").document(uid).set(donnees)
                .addOnSuccessListener {
                    synchroniserIndexConnexion(uid, e, tel) {
                    inscriptionEnCours = false
                    compteConnecteId = uid
                    prefs.edit().putString(CONNECTED_ACCOUNT, uid).apply()

                    if (estLivreur) {
                        db.collection("NotificationsAdmin").add(hashMapOf(
                            "titre" to "Nouveau profil livreur à valider",
                            "message" to "$n vient de créer un profil livreur. Il doit payer 3 000 F CFA et attendre votre activation.",
                            "livreurId" to uid,
                            "date" to java.util.Date(),
                            "lu" to false
                        ))
                        enregistrerEvenement("Nouveau profil livreur à valider — $n")
                    }

                    if (estVendeur) {
                        toast("Bienvenue dans votre espace vendeur")
                        afficherEspaceVendeur()
                    } else if (estLivreur) {
                        toast("Bienvenue dans votre espace livreur")
                        afficherEspaceLivreur()
                    } else {
                        toast("Bienvenue dans votre espace client")
                        afficherAccueil()
                    }
                    }
                }
                .addOnFailureListener { erreur ->
                    inscriptionEnCours = false
                    toast("Profil non enregistré : ${erreur.message}")
                }
        }

        auth.createUserWithEmailAndPassword(emailAuth, mdp)
            .addOnSuccessListener { resultat ->
                val uid = resultat.user?.uid
                if (uid == null) {
                    inscriptionEnCours = false
                    toast("Impossible de créer le compte")
                } else {
                    enregistrerProfil(uid)
                }
            }
            .addOnFailureListener { erreur ->
                val emailDejaUtilise =
                    erreur is com.google.firebase.auth.FirebaseAuthUserCollisionException ||
                    (erreur.message?.contains("already in use", ignoreCase = true) == true)

                if (emailDejaUtilise) {
                    // Une tentative précédente a probablement créé Auth sans le profil Firestore.
                    auth.signInWithEmailAndPassword(emailAuth, mdp)
                        .addOnSuccessListener { resultat ->
                            val uid = resultat.user?.uid
                            if (uid == null) {
                                inscriptionEnCours = false
                                toast("Connexion au compte existant impossible")
                            } else {
                                enregistrerProfil(uid)
                            }
                        }
                        .addOnFailureListener { connexionErreur ->
                            inscriptionEnCours = false
                            toast("Ce numéro possède déjà un compte. Utilisez le mot de passe déjà créé ou connectez-vous. Détail : ${connexionErreur.message}")
                        }
                } else {
                    inscriptionEnCours = false
                    toast("Inscription impossible : ${erreur.message}")
                }
            }
    }

    root.addView(boutonInscription)

    // ====================================================
    // RETOUR
    // ====================================================

    root.addView(
        bouton("⬅ Retour") {
            afficherCreationCompte()
        }
    )

    setContentView(scroll(root))
}


// ========================================================
// 3 - CONNEXION FIREBASE CLIENT ET VENDEUR
// ========================================================


/**
 * Identifiants de connexion privés et stables.
 * Le téléphone et l'e-mail pointent vers le même compte Firebase Auth.
 */
private fun hashIdentifiantConnexion(valeur: String): String {
    val octets = java.security.MessageDigest.getInstance("SHA-256")
        .digest(valeur.toByteArray(Charsets.UTF_8))
    return octets.joinToString("") { octet ->
        "%02x".format(octet.toInt() and 0xff)
    }
}

private fun synchroniserIndexConnexion(
    uid: String,
    emailProfil: String,
    telephoneProfil: String,
    termine: () -> Unit
) {
    val utilisateur = FirebaseAuth.getInstance().currentUser
    if (utilisateur == null || utilisateur.uid != uid) {
        termine()
        return
    }

    val aliasStable = "u" + uid + "@compte.vieespoir.com"
    val ancienAlias = utilisateur.email ?: aliasStable

    // On vérifie d'abord que les index sont bien enregistrés avant de changer
    // l'adresse technique Firebase : ainsi, les anciens comptes gardent leur
    // ancienne connexion téléphone si les règles Firestore ne sont pas encore publiées.
    fun enregistrerIndex(emailAuth: String, resultat: (Boolean) -> Unit) {
        val donnees = hashMapOf<String, Any>("uid" to uid, "authEmail" to emailAuth)
        val numero = telephoneProfil.filter { it.isDigit() }
        val emailNormalise = emailProfil.trim().lowercase(Locale.ROOT)
        var restantes = 0
        var toutReussi = true
        var termineUneFois = false

        fun operationTerminee(ok: Boolean) {
            if (!ok) toutReussi = false
            restantes--
            if (restantes <= 0 && !termineUneFois) {
                termineUneFois = true
                resultat(toutReussi)
            }
        }

        if (numero.length >= 8) {
            restantes++
            db.collection("IndexConnexionTelephone")
                .document(hashIdentifiantConnexion(numero))
                .set(donnees)
                .addOnCompleteListener { operationTerminee(it.isSuccessful) }
        }

        if (android.util.Patterns.EMAIL_ADDRESS.matcher(emailNormalise).matches()) {
            restantes++
            val referenceEmail = db.collection("IndexConnexionEmail")
                .document(hashIdentifiantConnexion(emailNormalise))
            referenceEmail.get()
                .addOnSuccessListener { existant ->
                    val proprietaire = existant.getString("uid")
                    if (!existant.exists() || proprietaire == uid) {
                        referenceEmail.set(donnees)
                            .addOnCompleteListener { operationTerminee(it.isSuccessful) }
                    } else {
                        Log.w("CONNEXION", "Adresse e-mail déjà associée à un autre compte")
                        operationTerminee(false)
                    }
                }
                .addOnFailureListener { erreur ->
                    Log.e("CONNEXION", "Lecture de l'index e-mail impossible", erreur)
                    operationTerminee(false)
                }
        }

        if (restantes == 0 && !termineUneFois) {
            termineUneFois = true
            resultat(true)
        }
    }

    if (ancienAlias.equals(aliasStable, ignoreCase = true)) {
        enregistrerIndex(aliasStable) { termine() }
        return
    }

    enregistrerIndex(ancienAlias) { indexInitialEnregistre ->
        if (!indexInitialEnregistre) {
            // Les règles Firestore ne sont probablement pas encore publiées.
            // Ne surtout pas changer l'e-mail Firebase dans ce cas.
            termine()
            return@enregistrerIndex
        }

        utilisateur.updateEmail(aliasStable)
            .addOnSuccessListener {
                enregistrerIndex(aliasStable) { indexFinalEnregistre ->
                    if (indexFinalEnregistre) {
                        termine()
                    } else {
                        // En cas d'échec de mise à jour des index, on restaure
                        // l'ancien alias pour éviter de bloquer la connexion.
                        utilisateur.updateEmail(ancienAlias)
                            .addOnCompleteListener { termine() }
                    }
                }
            }
            .addOnFailureListener { erreur ->
                Log.w("CONNEXION", "Migration de l'alias Auth reportée", erreur)
                termine()
            }
    }
}

private fun afficherConnexion() {

    val root = layoutBase()
    root.addView(titre("🔐 Connexion à mon compte"))

    // Un seul champ accepte l'e-mail ou le téléphone.
    val identifiant = EditText(this).apply {
        hint = "E-mail ou numéro de téléphone"
        inputType = InputType.TYPE_CLASS_TEXT
        setSingleLine(true)
    }

    val password = EditText(this).apply {
        hint = "Mot de passe"
        inputType = InputType.TYPE_CLASS_TEXT or
            InputType.TYPE_TEXT_VARIATION_PASSWORD
        setSingleLine(true)
    }

    root.addView(identifiant)
    root.addView(password)

    var connexionEnCours = false

    root.addView(boutonVert("🔓 Se connecter") {
        if (connexionEnCours) return@boutonVert

        val valeur = identifiant.text.toString().trim()
        val mdp = password.text.toString()

        if (valeur.isEmpty()) {
            toast("Entrez votre e-mail ou votre numéro de téléphone")
            return@boutonVert
        }
        if (mdp.isEmpty()) {
            toast("Entrez votre mot de passe")
            return@boutonVert
        }

        val estEmail = valeur.contains("@")
        val emailNormalise = valeur.lowercase(Locale.ROOT)
        val numeroNormalise = valeur.filter { it.isDigit() }

        if (estEmail && !android.util.Patterns.EMAIL_ADDRESS.matcher(emailNormalise).matches()) {
            toast("Adresse e-mail invalide")
            return@boutonVert
        }
        if (!estEmail && numeroNormalise.length < 8) {
            toast("Entrez un numéro de téléphone valide")
            return@boutonVert
        }

        connexionEnCours = true
        toast("Connexion en cours...")

        fun terminerAvecFirebase(emailAuth: String) {
            FirebaseAuth.getInstance()
                .signInWithEmailAndPassword(emailAuth, mdp)
                .addOnSuccessListener { resultat ->
                    val uid = resultat.user?.uid
                    if (uid == null) {
                        FirebaseAuth.getInstance().signOut()
                        connexionEnCours = false
                        toast("Impossible de récupérer votre compte")
                        return@addOnSuccessListener
                    }

                    // Le compte administrateur est reconnu par son UID Firebase.
                    if (uid == "1kpZWN50IHhvz4y4OxS60MVjckx1") {
                        connexionEnCours = false
                        compteConnecteId = uid
                        adminConnecte = true
                        prefs.edit().putString(CONNECTED_ACCOUNT, uid).apply()
                        toast("Bienvenue dans votre espace administrateur")
                        afficherAdministration()
                        return@addOnSuccessListener
                    }

                    db.collection("Comptes").document(uid).get()
                        .addOnSuccessListener { document ->
                            if (!document.exists()) {
                                FirebaseAuth.getInstance().signOut()
                                connexionEnCours = false
                                toast("Profil introuvable. Contactez l'administrateur.")
                                return@addOnSuccessListener
                            }

                            val role = (
                                document.getString("role")
                                    ?: document.getString("type")
                                    ?: "client"
                                ).trim().lowercase(Locale.ROOT)

                            if (role !in listOf("client", "vendeur", "livreur")) {
                                FirebaseAuth.getInstance().signOut()
                                connexionEnCours = false
                                toast("Type de compte non reconnu ou non autorisé")
                                return@addOnSuccessListener
                            }

                            val valide = document.getBoolean("valide") == true
                            val emailProfil = document.getString("email") ?: ""
                            val telephoneProfil = document.getString("telephone") ?: ""

                            compteConnecteId = uid
                            prefs.edit().putString(CONNECTED_ACCOUNT, uid).apply()

                            val compteFirebase = Compte(
                                id = uid,
                                nom = document.getString("nom") ?: "",
                                entreprise = document.getString("entreprise") ?: "",
                                email = emailProfil,
                                telephone = telephoneProfil,
                                adresse = document.getString("adresse") ?: "",
                                motDePasse = "",
                                type = role.uppercase(Locale.ROOT),
                                pays = document.getString("pays") ?: "",
                                ville = document.getString("ville") ?: "",
                                commune = document.getString("commune") ?: "",
                                quartier = document.getString("quartier") ?: "",
                                adressePrecise = document.getString("adressePrecise") ?: "",
                                dateCreation = document.getLong("dateCreation")
                                    ?: System.currentTimeMillis(),
                                valide = valide
                            )

                            comptes.removeAll { it.id == uid }
                            comptes.add(compteFirebase)

                            synchroniserIndexConnexion(uid, emailProfil, telephoneProfil) {
                                connexionEnCours = false
                                when (role) {
                                    "livreur" -> {
                                        toast("Bienvenue dans votre espace livreur")
                                        afficherEspaceLivreur()
                                    }
                                    "vendeur" -> {
                                        if (!valide) {
                                            toast("Votre compte vendeur est en attente de validation")
                                        } else {
                                            toast("Bienvenue dans votre espace vendeur")
                                        }
                                        afficherEspaceVendeur()
                                    }
                                    else -> {
                                        toast("Bienvenue dans votre espace client")
                                        afficherAccueil()
                                    }
                                }
                            }
                        }
                        .addOnFailureListener { erreur ->
                            FirebaseAuth.getInstance().signOut()
                            connexionEnCours = false
                            toast("Erreur de chargement du profil : ${erreur.message}")
                        }
                }
                .addOnFailureListener { erreur ->
                    Log.e("CONNEXION", "Échec de connexion Firebase", erreur)
                    connexionEnCours = false
                    FirebaseAuth.getInstance().signOut()
                    toast("Connexion impossible. Vérifiez votre identifiant et votre mot de passe.")
                }
        }

        if (estEmail) {
            // D'abord les comptes Firebase utilisant directement leur e-mail.
            FirebaseAuth.getInstance()
                .signInWithEmailAndPassword(emailNormalise, mdp)
                .addOnSuccessListener { resultat ->
                    val uid = resultat.user?.uid
                    if (uid == "1kpZWN50IHhvz4y4OxS60MVjckx1") {
                        connexionEnCours = false
                        compteConnecteId = uid
                        adminConnecte = true
                        prefs.edit().putString(CONNECTED_ACCOUNT, uid).apply()
                        toast("Bienvenue dans votre espace administrateur")
                        afficherAdministration()
                    } else if (uid != null) {
                        db.collection("Comptes").document(uid).get()
                            .addOnSuccessListener { profil ->
                                if (!profil.exists()) {
                                    FirebaseAuth.getInstance().signOut()
                                    connexionEnCours = false
                                    toast("Profil introuvable. Vérifiez vos identifiants.")
                                } else {
                                    val role = (profil.getString("role")
                                        ?: profil.getString("type") ?: "client")
                                        .trim().lowercase(Locale.ROOT)
                                    if (role !in listOf("client", "vendeur", "livreur")) {
                                        FirebaseAuth.getInstance().signOut()
                                        connexionEnCours = false
                                        toast("Type de compte non reconnu")
                                    } else {
                                        val emailProfil = profil.getString("email") ?: ""
                                        val telephoneProfil = profil.getString("telephone") ?: ""
                                        synchroniserIndexConnexion(uid, emailProfil, telephoneProfil) {
                                            connexionEnCours = false
                                            compteConnecteId = uid
                                            prefs.edit().putString(CONNECTED_ACCOUNT, uid).apply()
                                            when (role) {
                                                "livreur" -> { toast("Bienvenue dans votre espace livreur"); afficherEspaceLivreur() }
                                                "vendeur" -> {
                                                    if (profil.getBoolean("valide") != true) toast("Votre compte vendeur est en attente de validation")
                                                    else toast("Bienvenue dans votre espace vendeur")
                                                    afficherEspaceVendeur()
                                                }
                                                else -> { toast("Bienvenue dans votre espace client"); afficherAccueil() }
                                            }
                                        }
                                    }
                                }
                            }
                            .addOnFailureListener { erreur ->
                                FirebaseAuth.getInstance().signOut()
                                connexionEnCours = false
                                toast("Erreur de profil : ${erreur.message}")
                            }
                    } else {
                        FirebaseAuth.getInstance().signOut()
                        connexionEnCours = false
                        toast("Compte Firebase introuvable")
                    }
                }
                .addOnFailureListener {
                    // Les comptes existants créés avec un téléphone utilisent un index sécurisé.
                    val hashEmail = hashIdentifiantConnexion(emailNormalise)
                    db.collection("IndexConnexionEmail").document(hashEmail).get()
                        .addOnSuccessListener { index ->
                            val emailAuth = index.getString("authEmail")
                            if (index.exists() && !emailAuth.isNullOrBlank()) {
                                terminerAvecFirebase(emailAuth)
                            } else {
                                connexionEnCours = false
                                toast("E-mail non encore associé. Connectez-vous une fois avec votre téléphone pour activer cette méthode.")
                            }
                        }
                        .addOnFailureListener { erreur ->
                            connexionEnCours = false
                            toast("Lecture de l'index e-mail refusée. Les règles Firestore doivent autoriser la lecture d'un index exact. Détail : ${erreur.message}")
                        }
                }
        } else {
            val hashTelephone = hashIdentifiantConnexion(numeroNormalise)
            db.collection("IndexConnexionTelephone").document(hashTelephone).get()
                .addOnSuccessListener { index ->
                    val emailAuth = index.getString("authEmail")
                    if (index.exists() && !emailAuth.isNullOrBlank()) {
                        terminerAvecFirebase(emailAuth)
                    } else {
                        // Compatibilité avec les comptes créés avant cette mise à jour.
                        terminerAvecFirebase("tel${numeroNormalise}@compte.vieespoir.com")
                    }
                }
                .addOnFailureListener { erreur ->
                    Log.w("CONNEXION", "Index téléphone indisponible", erreur)
                    terminerAvecFirebase("tel${numeroNormalise}@compte.vieespoir.com")
                }
        }
    })

    root.addView(bouton("🔑 Mot de passe oublié ?") {
        afficherMotDePasseOublie()
    })

    root.addView(bouton("➕ Créer un nouveau compte") {
        afficherCreationCompte()
    })

    setContentView(scroll(root))
}

// ========================================================  
// MOT DE PASSE OUBLIE  
// ========================================================  

private fun afficherMotDePasseOublie() {  

    val champ =  
        EditText(this).apply {  

            hint =  
                "Votre adresse e-mail"  

            inputType =  
                InputType.TYPE_CLASS_TEXT or  
                InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS  
        }  

    AlertDialog.Builder(this)  
        .setTitle(  
            "🔑 Mot de passe oublié"  
        )  
        .setMessage(  
            "Dans cette version locale, la récupération automatique n'est pas encore connectée à un serveur."  
        )  
        .setView(champ)  
        .setNegativeButton(  
            "Annuler",  
            null  
        )  
        .setPositiveButton(  
            "Continuer"  
        ) { _, _ ->  

            val email =  
                champ.text  
                    .toString()  
                    .trim()  

            val compte =  
                comptes.find {  

                    it.email.equals(  
                        email,  
                        ignoreCase = true  
                    )  
                }  

            if (compte == null) {  

                toast(  
                    "Compte introuvable"  
                )  

            } else {  

                toast(  
                    "Contactez l'administrateur pour réinitialiser le mot de passe."  
                )  
            }  
        }  
        .show()  
}  

   // ========================================================
// ESPACE VENDEUR (MODERNISÉ)
// ========================================================

private fun afficherEspaceVendeur() {
    // Ne jamais se fier au rôle conservé dans le cache local :
    // le rôle réel est relu depuis le profil Firestore du compte connecté.
    val utilisateur = FirebaseAuth.getInstance().currentUser
    if (utilisateur == null) {
        compteConnecteId = ""
        prefs.edit().remove(CONNECTED_ACCOUNT).apply()
        toast("Veuillez vous connecter")
        afficherConnexion()
        return
    }

    val uid = utilisateur.uid
    val attente = layoutBase()
    attente.addView(titre("🏪 Vérification de votre espace vendeur"))
    attente.addView(texte("Vérification du rôle et du profil...", 15f))
    setContentView(scroll(attente))

    db.collection("Comptes").document(uid).get()
        .addOnSuccessListener { document ->
            if (!document.exists()) {
                comptes.removeAll { it.id == uid }
                compteConnecteId = ""
                prefs.edit().remove(CONNECTED_ACCOUNT).apply()
                toast("Profil introuvable. Reconnectez-vous ou contactez l'administrateur.")
                afficherConnexion()
                return@addOnSuccessListener
            }

            val role = (
                document.getString("role")
                    ?: document.getString("type")
                    ?: ""
                ).trim().lowercase(Locale.ROOT)

            // Un compte livreur/client ne doit jamais hériter de l'ancien écran vendeur.
            if (role != "vendeur") {
                when (role) {
                    "livreur" -> {
                        toast("Ce compte est un compte livreur. Ouverture de l'espace livreur.")
                        afficherEspaceLivreur()
                    }
                    "client" -> {
                        toast("Ce compte est un compte client.")
                        afficherAccueil()
                    }
                    else -> {
                        toast("Rôle du compte non reconnu. Contactez l'administrateur.")
                        afficherCompte()
                    }
                }
                return@addOnSuccessListener
            }

            val profil = Compte(
                id = uid,
                nom = document.getString("nom") ?: "",
                entreprise = document.getString("entreprise") ?: "",
                email = document.getString("email") ?: utilisateur.email ?: "",
                telephone = document.getString("telephone") ?: "",
                adresse = document.getString("adresse") ?: "",
                motDePasse = "",
                type = "VENDEUR",
                dateCreation = document.getLong("dateCreation") ?: System.currentTimeMillis(),
                valide = document.getBoolean("valide") == true,
                abonnementActif = document.getBoolean("abonnementActif") == true,
                dateDebutAbonnement = document.getLong("dateDebutAbonnement") ?: 0L,
                dateFinAbonnement = document.getLong("dateFinAbonnement") ?: 0L,
                formuleAbonnement = (document.getLong("formuleAbonnement") ?: 0L).toInt(),
                pays = document.getString("pays") ?: "",
                ville = document.getString("ville") ?: "",
                commune = document.getString("commune") ?: "",
                quartier = document.getString("quartier") ?: "",
                adressePrecise = document.getString("adressePrecise") ?: ""
            )

            comptes.removeAll { it.id == uid }
            comptes.add(profil)
            compteConnecteId = uid
            prefs.edit().putString(CONNECTED_ACCOUNT, uid).apply()

            if (!profil.valide) {
                toast("Votre compte vendeur est en attente de validation.")
            } else {
                toast("Bienvenue dans votre espace vendeur.")
            }
            rendreUiEspaceVendeur(profil)
        }
        .addOnFailureListener { erreur ->
            Log.e("ESPACE_VENDEUR", "Impossible de vérifier le profil", erreur)
            toast("Impossible de vérifier votre rôle : ${erreur.localizedMessage}")
            afficherCompte()
        }
}

// TABLEAU DE BORD PROFESSIONNEL VENDEUR
// VIE ESPOIR MARKETING
// ========================================================

private fun rendreUiEspaceVendeur(compte: Compte) {

    val root = layoutBase()

    val vertFonce = Color.rgb(15, 75, 45)
    val vertClair = Color.rgb(235, 247, 238)
    val blanc = Color.WHITE
    val gris = Color.DKGRAY

    fun dp(v: Int): Int =
        (v * resources.displayMetrics.density).toInt()

    root.setBackgroundColor(vertClair)

    // ========================================================
    // EN-TÊTE
    // ========================================================

    val entete = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(20), dp(25), dp(20), dp(25))
        setBackgroundColor(vertFonce)
    }

    entete.addView(TextView(this).apply {
        text = "VIE ESPOIR MARKETING"
        textSize = 23f
        setTextColor(blanc)
        typeface = Typeface.DEFAULT_BOLD
    })

    entete.addView(TextView(this).apply {
        text = "ESPACE PROFESSIONNEL VENDEUR"
        textSize = 13f
        setTextColor(Color.LTGRAY)
    })

    entete.addView(TextView(this).apply {
        text = "Bienvenue ${compte.nom}"
        textSize = 18f
        setTextColor(blanc)
        typeface = Typeface.DEFAULT_BOLD
        setPadding(0, dp(15), 0, 0)
    })

    root.addView(entete)

    // ========================================================
    // PROFIL VENDEUR
    // ========================================================

    val profil = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(18), dp(18), dp(18), dp(18))
        setBackgroundColor(blanc)
        elevation = dp(4).toFloat()
    }

    profil.addView(TextView(this).apply {
        text = "👤 MON PROFIL PROFESSIONNEL"
        textSize = 17f
        setTextColor(vertFonce)
        typeface = Typeface.DEFAULT_BOLD
    })

    profil.addView(TextView(this).apply {
        text = "Responsable : ${compte.nom}\n" +
            "Boutique : ${compte.entreprise.ifBlank { "Non renseignée" }}\n" +
            "Téléphone : ${compte.telephone.ifBlank { "Non renseigné" }}\n" +
            "Email : ${compte.email}"
        textSize = 14f
        setTextColor(gris)
        setPadding(0, dp(12), 0, 0)
    })

    root.addView(profil, LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT,
        LinearLayout.LayoutParams.WRAP_CONTENT
    ).apply {
        setMargins(dp(12), dp(12), dp(12), dp(8))
    })

    // ========================================================
    // ABONNEMENT
    // ========================================================

    val jours = joursGratuitsRestants(compte)

    root.addView(boutonVert(
        if (jours > 0)
            "🎁 Période gratuite : $jours jour(s) restant(s)"
        else
            "💎 Consulter mon abonnement"
    ) {
        afficherAbonnement()
    })

    // ========================================================
    // TITRE DES MENUS
    // ========================================================

    root.addView(TextView(this).apply {
        text = "GESTION DE MON ACTIVITÉ"
        textSize = 18f
        setTextColor(vertFonce)
        typeface = Typeface.DEFAULT_BOLD
        setPadding(dp(16), dp(18), dp(16), dp(10))
    })

    // ========================================================
    // FABRICATION DES CARTES
    // ========================================================

    fun creerCarte(
        icone: String,
        nom: String,
        description: String,
        action: () -> Unit
    ): LinearLayout {

        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(15), dp(8), dp(15))
            setBackgroundColor(blanc)
            elevation = dp(4).toFloat()
            isClickable = true
            isFocusable = true

            addView(TextView(this@MainActivity).apply {
                text = icone
                textSize = 30f
                gravity = Gravity.CENTER
            })

            addView(TextView(this@MainActivity).apply {
                text = nom
                textSize = 14f
                setTextColor(vertFonce)
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setPadding(0, dp(8), 0, dp(5))
            })

            addView(TextView(this@MainActivity).apply {
                text = description
                textSize = 11f
                setTextColor(gris)
                gravity = Gravity.CENTER
            })

            setOnClickListener {
                action()
            }
        }
    }

    // ========================================================
    // DISPOSITION DE DEUX CARTES PAR LIGNE
    // ========================================================

    fun ajouterLigne(
        gauche: LinearLayout,
        droite: LinearLayout
    ) {
        val ligne = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }

        ligne.addView(gauche, LinearLayout.LayoutParams(
            0, dp(145), 1f
        ).apply {
            setMargins(dp(6), dp(6), dp(6), dp(6))
        })

        ligne.addView(droite, LinearLayout.LayoutParams(
            0, dp(145), 1f
        ).apply {
            setMargins(dp(6), dp(6), dp(6), dp(6))
        })

        root.addView(ligne)
    }

    // ========================================================
    // MENUS VENDEUR
    // ========================================================

    ajouterLigne(
        creerCarte("➕", "Ajouter produit", "Publier un produit") {
            afficherAjouterProduit()
        },
        creerCarte("🛍️", "Mes produits", "Gérer mes produits") {
            afficherMesProduitsVendeur()
        }
    )

    ajouterLigne(
        creerCarte("📦", "Mes commandes", "Gérer les commandes") {
            afficherCommandes()
        },
        creerCarte("📊", "Tableau de bord", "Voir mes résultats") {
            afficherTableauDeBord()
        }
    )

    ajouterLigne(
        creerCarte("🏬", "Gestion du stock", "Inventaire et quantités") {
            afficherStock()
        },
        creerCarte("🚚", "Livreurs & livraisons", "Attribuer les commandes") {
            afficherGestionLivreursVendeur()
        }
    )

    ajouterLigne(
        creerCarte("💰", "Mes finances", "Recettes et commissions") {
            afficherFinancesVendeur()
        },
        creerCarte("💎", "Abonnement", "Gérer mon abonnement") {
            afficherAbonnement()
        }
    )

    ajouterLigne(
        creerCarte("🔔", "Notifications", "Voir mes alertes") {
            afficherNotificationsVendeur()
        },
        creerCarte("⚙️", "Mon profil", "Informations de ma boutique") {
            afficherProfilVendeur()
        }
    )

    // ========================================================
    // DÉCONNEXION
    // ========================================================

    root.addView(bouton("🚪 SE DÉCONNECTER") {
        deconnecter()
    })

    setContentView(scroll(root))
    marquerPagePrincipaleEspace("VENDEUR")
}

// ========================================================
// MES PRODUITS VENDEUR (MODERNISÉ)
// ========================================================
  
// ========================================================
// VIE ESPOIR MARKETING
// GESTION PROFESSIONNELLE DES PRODUITS
// ========================================================

private fun afficherMesProduitsVendeur() {

    val compte = compteActuel()

    if (compte == null) {
        afficherConnexion()
        return
    }

    val uidAuth = FirebaseAuth.getInstance().currentUser?.uid
    val uidAdmin = "1kpZWN50IHhvz4y4OxS60MVjckx1"

    val estAdmin =
        compte.id == uidAdmin ||
        uidAuth == uidAdmin ||
        compte.type.equals("admin", ignoreCase = true)

    val root = layoutBase()

    root.setPadding(16, 12, 16, 20)
    root.setBackgroundColor(Color.rgb(244, 248, 245))

    // ====================================================
    // TITRE
    // ====================================================

    val entete = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(18, 22, 18, 22)
        background = android.graphics.drawable.GradientDrawable().apply {
            setColor(Color.rgb(20, 95, 53))
            cornerRadius = 24f
        }
    }

    entete.addView(
        texte("GESTION DES PRODUITS", 23f).apply {
            setTextColor(Color.WHITE)
            setTypeface(null, android.graphics.Typeface.BOLD)
        }
    )

    entete.addView(
        texte("Gérez votre boutique en toute simplicité", 14f).apply {
            setTextColor(Color.WHITE)
            setPadding(0, 8, 0, 0)
        }
    )

    root.addView(entete)

    // ====================================================
    // STATISTIQUES
    // ====================================================

    val liste = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
    }

    root.addView(liste)

    val produitsVendeur = produits.filter { produit ->

        estAdmin ||
        produit.vendeurId == compte.id ||
        (uidAuth != null && produit.vendeurId == uidAuth) ||
        (
            produit.vendeurId.isBlank() &&
            (
                produit.vendeur == compte.nom ||
                produit.entreprise == compte.entreprise
            )
        )
    }

    val disponibles = produitsVendeur.count {
        it.actif && it.stock > 0
    }

    val stockTotal = produitsVendeur.sumOf {
        it.stock
    }

    val statistiques = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        setPadding(0, 15, 0, 15)
    }

    fun ajouterStatistique(titreStat: String, valeur: String) {

        val carte = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(12, 16, 12, 16)
            background =
                android.graphics.drawable.GradientDrawable().apply {
                    setColor(Color.WHITE)
                    cornerRadius = 18f
                    setStroke(1, Color.rgb(225, 235, 228))
                }

            layoutParams = LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.WRAP_CONTENT,
                1f
            ).apply {
                marginEnd = 6
                marginStart = 6
            }
        }

        carte.addView(
            texte(valeur, 25f).apply {
                setTextColor(Color.rgb(20, 95, 53))
                setTypeface(null, android.graphics.Typeface.BOLD)
                gravity = Gravity.CENTER
            }
        )

        carte.addView(
            texte(titreStat, 12f).apply {
                setTextColor(Color.DKGRAY)
                gravity = Gravity.CENTER
            }
        )

        statistiques.addView(carte)
    }

    ajouterStatistique("Produits", produitsVendeur.size.toString())
    ajouterStatistique("Disponibles", disponibles.toString())
    ajouterStatistique("Stock total", stockTotal.toString())

    root.addView(statistiques)

    // ====================================================
    // SAUVEGARDE FIREBASE
    // ====================================================

    fun sauvegarderGestion(produit: Produit) {

        val utilisateur = FirebaseAuth.getInstance().currentUser

        if (utilisateur == null) {
            toast("Session expirée")
            afficherConnexion()
            return
        }

        if (produit.vendeurId.isBlank() && !estAdmin) {
            produit.vendeurId = utilisateur.uid
        }

        if (produit.stock <= 0) {
            produit.stock = 0
            produit.actif = false
        }

        val donnees = hashMapOf<String, Any>(
            "id" to produit.id,
            "nom" to produit.nom,
            "prix" to produit.prix,
            "prixPromotionnel" to produit.prixPromotionnel,
            "marque" to produit.marque,
            "reference" to produit.reference,
            "variantes" to produit.variantes,
            "categorie" to produit.categorie,
            "famille" to produit.famille,
            "stock" to produit.stock,
            "description" to produit.description,
            "images" to produit.images.toList(),
            "vendeur" to produit.vendeur,
            "entreprise" to produit.entreprise,
            "vendeurId" to produit.vendeurId,
            "actif" to produit.actif,
            "disponible" to (produit.stock > 0 && produit.actif),
            "videoUrl" to produit.videoUrl,
            "videoMiniature" to produit.videoMiniature
        )

        FirebaseFirestore.getInstance()
            .collection("Produits")
            .document(produit.id)
            .set(
                donnees,
                com.google.firebase.firestore.SetOptions.merge()
            )
            .addOnSuccessListener {

                sauvegarderProduitsLocalement()

                toast("✅ Produit enregistré avec succès")

                afficherEnRemplacantEcran { afficherMesProduitsVendeur() }
            }
            .addOnFailureListener { erreur ->

                toast(
                    "Erreur Firebase : ${erreur.localizedMessage}"
                )
            }
    }



    // ====================================================
    // MODIFICATION COMPLETE
    // ====================================================

    fun afficherModification(produit: Produit) {

        val formulaire = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 12, 24, 12)
        }

        val champNom = EditText(this).apply {
            hint = "Nom du produit"
            setText(produit.nom)
        }

        val champPrix = EditText(this).apply {
            hint = "Prix de vente (FCFA)"
            setText(produit.prix)
        }

        val champCategorie = EditText(this).apply {
            hint = "Catégorie"
            setText(produit.categorie)
        }

        val champStock = EditText(this).apply {
            hint = "Quantité en stock"
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
            setText(produit.stock.toString())
        }

        val champDescription = EditText(this).apply {
            hint = "Description du produit"
            setText(produit.description)
            minLines = 3
            gravity = Gravity.TOP
        }

        formulaire.addView(texte("INFORMATIONS DU PRODUIT", 15f))
        formulaire.addView(champNom)
        formulaire.addView(champPrix)
        formulaire.addView(champCategorie)
        formulaire.addView(champStock)
        formulaire.addView(champDescription)

        val dialogue = AlertDialog.Builder(this)
            .setTitle("✏️ Modifier le produit")
            .setView(formulaire)
            .setNegativeButton("Annuler", null)
            .setPositiveButton("Enregistrer", null)
            .setNeutralButton("🗑️ Supprimer", null)
            .create()

        dialogue.setOnShowListener {

            dialogue.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener {

                    val nom = champNom.text.toString().trim()
                    val prix = champPrix.text.toString().trim()
                    val categorie = champCategorie.text.toString().trim()
                    val stock = champStock.text.toString().toIntOrNull()
                    val description = champDescription.text.toString().trim()

                    if (
                        nom.isEmpty() ||
                        prix.isEmpty() ||
                        categorie.isEmpty() ||
                        stock == null ||
                        stock < 0
                    ) {
                        toast("Vérifiez les informations du produit")
                        return@setOnClickListener
                    }

                    produit.nom = nom
                    produit.prix = prix
                    produit.categorie = categorie
                    produit.stock = stock
                    produit.description = description

                    dialogue.dismiss()

                    sauvegarderGestion(produit)
                }

            dialogue.getButton(AlertDialog.BUTTON_NEUTRAL)
                .setOnClickListener {

                    dialogue.dismiss()
                    supprimerProduit(produit)
                }
        }

        dialogue.show()
    }

    // ====================================================
    // AJOUTER UNE PHOTO PAR URL
    // ====================================================

    fun ajouterPhotoURL(produit: Produit) {

        val champ = EditText(this).apply {
            hint = "Adresse URL de la photo"
        }

        AlertDialog.Builder(this)
            .setTitle("Ajouter une photo")
            .setView(champ)
            .setNegativeButton("Annuler", null)
            .setPositiveButton("Ajouter") { _, _ ->

                val url = champ.text.toString().trim()

                if (
                    !url.startsWith("https://") &&
                    !url.startsWith("http://")
                ) {
                    toast("Adresse de photo invalide")
                    return@setPositiveButton
                }

                if (!produit.images.contains(url)) {
                    produit.images.add(url)
                    sauvegarderGestion(produit)
                } else {
                    toast("Cette photo existe déjà")
                }
            }
            .show()
    }

    // ====================================================
    // RETIRER UNE PHOTO
    // ====================================================

    fun retirerPhoto(produit: Produit) {

        if (produit.images.isEmpty()) {
            toast("Aucune photo disponible")
            return
        }

        val photos = produit.images.toTypedArray()

        AlertDialog.Builder(this)
            .setTitle("Choisir la photo à retirer")
            .setItems(photos) { _, position ->

                AlertDialog.Builder(this)
                    .setTitle("Retirer cette photo ?")
                    .setNegativeButton("Annuler", null)
                    .setPositiveButton("Retirer") { _, _ ->

                        produit.images.removeAt(position)

                        sauvegarderGestion(produit)
                    }
                    .show()
            }
            .setNegativeButton("Fermer", null)
            .show()
    }

    

    // ====================================================
    // MODIFIER LE STOCK
    // ====================================================

    fun modifierStock(produit: Produit, ajouter: Boolean) {

        val champ = EditText(this).apply {
            hint = "Quantité"
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
        }

        AlertDialog.Builder(this)
            .setTitle(
                if (ajouter) "Ajouter au stock"
                else "Retirer du stock"
            )
            .setView(champ)
            .setNegativeButton("Annuler", null)
            .setPositiveButton("Valider") { _, _ ->

                val quantite =
                    champ.text.toString().toIntOrNull()

                if (quantite == null || quantite <= 0) {
                    toast("Quantité invalide")
                    return@setPositiveButton
                }

                if (ajouter) {

                    produit.stock += quantite

                    if (produit.stock > 0) {
                        produit.actif = true
                    }

                } else {

                    if (quantite > produit.stock) {
                        toast("Stock insuffisant")
                        return@setPositiveButton
                    }

                    produit.stock -= quantite

                    if (produit.stock == 0) {
                        produit.actif = false
                    }
                }

                sauvegarderGestion(produit)
            }
            .show()
    }


    // ====================================================
    // LISTE DES PRODUITS
    // ====================================================

    root.addView(
        texte("MES PRODUITS", 20f).apply {
            setTextColor(Color.rgb(25, 75, 45))
            setTypeface(null, android.graphics.Typeface.BOLD)
            setPadding(5, 12, 5, 12)
        }
    )

    if (produitsVendeur.isEmpty()) {

        liste.addView(
            texte("Vous n'avez encore aucun produit.", 16f).apply {
                gravity = Gravity.CENTER
                setPadding(20, 40, 20, 40)
            }
        )
    }

    for (produit in produitsVendeur) {

        val bloc = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(15, 15, 15, 15)

            background =
                android.graphics.drawable.GradientDrawable().apply {
                    setColor(Color.WHITE)
                    cornerRadius = 22f
                    setStroke(1, Color.rgb(225, 235, 228))
                }

            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = 18
            }
        }

        // Photo et informations existantes
        ajouterCarteProduit(bloc, produit)

        bloc.addView(
            texte(produit.nom, 19f).apply {
                setTextColor(Color.rgb(25, 75, 45))
                setTypeface(null, android.graphics.Typeface.BOLD)
                setPadding(0, 10, 0, 5)
            }
        )

        bloc.addView(
            texte("${produit.prix} FCFA", 18f).apply {
                setTextColor(Color.rgb(25, 125, 65))
                setTypeface(null, android.graphics.Typeface.BOLD)
            }
        )

        bloc.addView(
            texte("Catégorie : ${produit.categorie}", 14f)
        )

        bloc.addView(
            texte(
                "Stock : ${produit.stock} unités",
                14f
            )
        )

        val statut = when {
            produit.stock <= 0 -> "Rupture de stock"
            produit.actif -> "Disponible en boutique"
            else -> "Produit masqué"
        }

        bloc.addView(
            texte(
                statut,
                14f
            ).apply {
                setTextColor(
                    if (produit.actif && produit.stock > 0)
                        Color.rgb(25, 130, 65)
                    else
                        Color.rgb(190, 75, 55)
                )
                setPadding(0, 7, 0, 10)
            }
        )

        // Modifier
        bloc.addView(
            bouton("✏️ Modifier les informations") {
                afficherModification(produit)
            }
        )

        // Gestion des photos
        bloc.addView(
            bouton("📸 Ajouter une photo (URL)") {
                ajouterPhotoURL(produit)
            }
        )

        bloc.addView(
            bouton("🖼️ Retirer une photo") {
                retirerPhoto(produit)
            }
        )

        // Gestion du stock
        val ligneStock = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }

        ligneStock.addView(
            bouton("➖ Retirer stock") {
                modifierStock(produit, false)
            },
            LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.WRAP_CONTENT,
                1f
            )
        )

        ligneStock.addView(
            bouton("➕ Ajouter stock") {
                modifierStock(produit, true)
            },
            LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.WRAP_CONTENT,
                1f
            )
        )

        bloc.addView(ligneStock)

        // Visibilité boutique
        bloc.addView(
            bouton(
                if (produit.actif)
                    "👁️ Masquer de la boutique"
                else
                    "🛍️ Remettre en vente"
            ) {

                if (!produit.actif && produit.stock <= 0) {
                    toast("Ajoutez du stock avant la remise en vente")
                    return@bouton
                }

                produit.actif = !produit.actif

                sauvegarderGestion(produit)
            }
        )

        // Suppression
        bloc.addView(
            bouton("🗑️ Supprimer définitivement") {
                supprimerProduit(produit)
            }
        )

        liste.addView(bloc)
    }

    setContentView(scroll(root))
}
  private fun supprimerProduit(produit: Produit) {

    AlertDialog.Builder(this)
        .setTitle("⚠️ Supprimer le produit")
        .setMessage(
            "Voulez-vous vraiment supprimer définitivement ${produit.nom} ?"
        )
        .setNegativeButton("Annuler", null)
        .setPositiveButton("Supprimer") { _, _ ->

            FirebaseFirestore.getInstance()
                .collection("Produits")
                .document(produit.id)
                .delete()
                .addOnSuccessListener {

                    produits.removeAll {
                        it.id == produit.id
                    }

                    sauvegarderProduitsLocalement()

                    toast("Produit supprimé définitivement")

                    afficherEnRemplacantEcran { afficherMesProduitsVendeur() }
                }
                .addOnFailureListener { erreur ->

                    toast(
                        "Suppression impossible : ${erreur.localizedMessage}"
                    )
                }
        }
        .show()
}               
// ========================================================  
// COMPTE  
// ========================================================  

private fun afficherCompte(profilVerificationTerminee: Boolean = false) {

    val utilisateurFirebase = FirebaseAuth.getInstance().currentUser
    val uidAdmin = "1kpZWN50IHhvz4y4OxS60MVjckx1"

    // Si la session Firebase existe mais que le profil n'est pas encore chargé,
    // récupérer le profil au moment où l'utilisateur ouvre « Mon compte ».
    if (utilisateurFirebase != null &&
        utilisateurFirebase.uid != uidAdmin &&
        compteActuel() == null &&
        !profilVerificationTerminee
    ) {
        val attente = layoutBase()
        attente.addView(titre("👤 Mon compte"))
        attente.addView(texte("Vérification de votre session...", 16f))
        setContentView(scroll(attente))
        restaurerSessionFirebase { afficherCompte(true) }
        return
    }

    val compte = compteActuel()
    val root = layoutBase()
    root.addView(titre("👤 Mon compte"))

    if (utilisateurFirebase?.uid == uidAdmin || adminConnecte) {
        adminConnecte = true
        compteConnecteId = uidAdmin
        root.addView(texte("Votre session administrateur est active.", 17f, VERT))
        root.addView(boutonVert("🛡️ OUVRIR L'ESPACE ADMINISTRATEUR") {
            afficherAdministration()
        })
        root.addView(bouton("🚪 Se déconnecter") { deconnecter() })
    } else if (compte == null) {
        root.addView(texte(
            if (utilisateurFirebase != null)
                "Votre session est conservée, mais votre profil n'a pas pu être chargé. Réessayez."
            else
                "Vous n'êtes pas connecté.",
            18f
        ).apply {
            gravity = Gravity.CENTER
        })
        if (utilisateurFirebase != null) {
            root.addView(boutonVert("🔄 Réessayer") {
                restaurerSessionFirebase { afficherCompte(true) }
            })
        } else {
            root.addView(boutonVert("🔐 Se connecter") { afficherConnexion() })
        }
        root.addView(bouton("➕ Créer un compte") { afficherCreationCompte() })
    } else {
        val role = compte.type.trim().lowercase(Locale.ROOT)

        root.addView(texte(
            """
            👤 ${compte.nom}

            🏢 ${compte.entreprise}

            📧 ${compte.email}

            📞 ${compte.telephone}

            📍 ${compte.adresse}

            👤 Type : ${role.uppercase(Locale.ROOT)}
            """.trimIndent(),
            17f,
            VERT
        ).apply {
            gravity = Gravity.CENTER
            setBackgroundColor(Color.WHITE)
        })

        // Chaque rôle n'affiche que son propre espace.
        when (role) {
            "livreur" -> root.addView(boutonVert("🚚 ESPACE LIVREUR") {
                afficherEspaceLivreur()
            })
            "vendeur" -> root.addView(boutonVert("👨‍💼 ESPACE VENDEUR") {
                afficherEspaceVendeur()
            })
            "client" -> {
                root.addView(boutonVert("🛍️ ESPACE CLIENT") {
                    afficherAccueil()
                })
                root.addView(boutonVert("📦 SUIVRE MES COMMANDES") {
                    afficherMesCommandes()
                })
            }
            else -> root.addView(texte("Type de compte non reconnu. Contactez l'administrateur.", 15f))
        }

        root.addView(bouton("🚪 Se déconnecter") { deconnecter() })
    }

    setContentView(scroll(root))
}

private fun deconnecter() {
    // Fermer aussi la session Firebase Auth pour éviter de réutiliser
    // l'identifiant d'un ancien compte (vendeur, livreur ou client).
    FirebaseAuth.getInstance().signOut()
    compteConnecteId = ""
    adminConnecte = false
    comptes.clear()

    prefs.edit()
        .remove(CONNECTED_ACCOUNT)
        .apply()

    toast("Déconnexion effectuée")
    afficherAccueil()
}  

// ========================================================  
// ABONNEMENT  
// ========================================================  

private fun afficherAbonnement() {

    val compte = compteActuel()

    if (compte == null) {
        afficherConnexion()
        return
    }

    val root = layoutBase()

    root.addView(titre("💎 Abonnement vendeur"))

    val jours = joursGratuitsRestants(compte)

    if (jours > 0) {
        root.addView(
            texte(
                "🎁 Essai gratuit : $jours jour(s) restant(s).",
                18f,
                VERT
            ).apply {
                gravity = Gravity.CENTER
            }
        )
    }

    root.addView(
        texte(
            "Choisissez la durée de votre abonnement :",
            17f,
            VERT
        ).apply {
            gravity = Gravity.CENTER
        }
    )

    root.addView(
        boutonVert("💎 1 mois — 5 000 FCFA") {
            afficherPaiementAbonnement(1)
        }
    )

    root.addView(
        boutonVert("💎 2 mois — 10 000 FCFA") {
            afficherPaiementAbonnement(2)
        }
    )

    root.addView(
        boutonVert("💎 3 mois — 15 000 FCFA") {
            afficherPaiementAbonnement(3)
        }
    )

    setContentView(scroll(root))
}


private fun afficherPaiementAbonnement(mois: Int) {

    val montant = mois * 5000

    val root = layoutBase()

    root.addView(titre("💳 Paiement abonnement"))

    root.addView(
        texte(
            """
            Abonnement : $mois mois

            Montant : ${formaterNombre(montant)} FCFA

            Choisissez votre moyen de paiement.
            """.trimIndent(),
            18f,
            VERT
        ).apply {
            gravity = Gravity.CENTER
            setBackgroundColor(Color.WHITE)
        }
    )

    root.addView(
        boutonVert("🟠 Orange Money / Wave") {
            enregistrerDemandeAbonnement(
                mois,
                "ORANGE_WAVE"
            )
        }
    )

    root.addView(
        boutonVert("🟡 MTN Mobile Money") {
            enregistrerDemandeAbonnement(
                mois,
                "MTN"
            )
        }
    )

    root.addView(
        bouton("⬅️ Retour") {
            afficherAbonnement()
        }
    )

    root.addView(
        texte(
            "L'administrateur vérifiera votre paiement avant d'activer votre abonnement.",
            14f,
            Color.GRAY
        ).apply {
            gravity = Gravity.CENTER
        }
    )

    setContentView(scroll(root))
}


private fun activerAbonnementVendeur(
    demandeId: String,
    vendeurId: String,
    mois: Int
) {
    val uidAdmin = "1kpZWN50IHhvz4y4OxS60MVjckx1"
    val utilisateur = FirebaseAuth.getInstance().currentUser

    if (utilisateur == null || utilisateur.uid != uidAdmin) {
        toast("Accès réservé à l'administrateur")
        return
    }

    if (demandeId.isBlank() || vendeurId.isBlank() || mois !in 1..3) {
        toast("Informations d'abonnement invalides")
        return
    }

    val db = com.google.firebase.firestore.FirebaseFirestore.getInstance()

    val demandeRef = db.collection("PaiementsAbonnement")
        .document(demandeId)

    val compteRef = db.collection("Comptes")
        .document(vendeurId)

    val dateDebut = System.currentTimeMillis()

    val calendrier = java.util.Calendar.getInstance().apply {
        timeInMillis = dateDebut
        add(java.util.Calendar.MONTH, mois)
    }

    val dateFin = calendrier.timeInMillis
    val montantAttendu = mois * 5000L

    db.runTransaction { transaction ->

        val demande = transaction.get(demandeRef)
        val compte = transaction.get(compteRef)

        if (!demande.exists()) {
            throw Exception("Demande d'abonnement introuvable")
        }

        if (!compte.exists()) {
            throw Exception("Compte vendeur introuvable")
        }

        val statut = demande.getString("statut")

        if (statut != "en_attente") {
            throw Exception("Cette demande a déjà été traitée")
        }

        val idVendeurDemande = demande.getString("vendeurId")

        if (idVendeurDemande != vendeurId) {
            throw Exception("Identifiant vendeur incorrect")
        }

        val duree = (demande.get("formuleMois") as? Number)?.toInt()

        if (duree != mois) {
            throw Exception("Durée d'abonnement incorrecte")
        }

        val montant = (demande.get("montant") as? Number)?.toLong()

        if (montant != montantAttendu) {
            throw Exception("Montant du paiement incorrect")
        }

        transaction.update(
            compteRef,
            mapOf(
                "abonnementActif" to true,
                "dateDebutAbonnement" to dateDebut,
                "dateFinAbonnement" to dateFin,
                "formuleAbonnement" to mois
            )
        )

        transaction.update(
            demandeRef,
            mapOf(
                "statut" to "valide",
                "dateValidation" to
                    com.google.firebase.firestore.FieldValue.serverTimestamp()
            )
        )

        null

    }.addOnSuccessListener {

        toast("Abonnement vendeur activé avec succès !")

        afficherDemandesAbonnementAdmin()

    }.addOnFailureListener { erreur ->

        android.util.Log.e(
            "ACTIVATION_ABONNEMENT",
            "Erreur activation",
            erreur
        )

        toast("Échec activation : ${erreur.localizedMessage}")
    }
}

// ENREGISTREMENT DE LA DEMANDE D'ABONNEMENT

private fun enregistrerDemandeAbonnement(
    mois: Int,
    moyenPaiement: String
) {

    val compte = compteActuel()

    if (compte == null) {
        afficherConnexion()
        return
    }

    if (mois !in 1..3) {
        toast("Durée d'abonnement invalide")
        return
    }

    val uid = FirebaseAuth.getInstance()
        .currentUser?.uid

    if (uid.isNullOrBlank()) {
        toast("Veuillez vous reconnecter")
        afficherConnexion()
        return
    }

    val montant = mois * 5000

    val donnees = hashMapOf<String, Any>(
        "vendeurId" to uid,
        "nomVendeur" to compte.nom,
        "telephone" to compte.telephone,
        "formuleMois" to mois,
        "montant" to montant,
        "moyenPaiement" to moyenPaiement,
        "statut" to "en_attente",
        "dateDemande" to
            com.google.firebase.firestore.FieldValue.serverTimestamp()
    )

    com.google.firebase.firestore.FirebaseFirestore
        .getInstance()
        .collection("PaiementsAbonnement")
        .add(donnees)
        .addOnSuccessListener {

            toast(
                "Demande enregistrée. En attente de validation."
            )

            enregistrerEvenement(
                "Demande abonnement $mois mois — $moyenPaiement"
            )

            if (moyenPaiement == "ORANGE_WAVE") {
                appelerNumero(ORANGE_WAVE)
            } else {
                appelerNumero(MTN)
            }

        }
        .addOnFailureListener { erreur ->

            android.util.Log.e(
                "ABONNEMENT",
                "Erreur enregistrement demande",
                erreur
            )

            toast(
                "Impossible d'enregistrer la demande. Vérifiez votre connexion."
            )
        }
}


// ========================================================
// VIE ESPOIR MARKETING
// COMMANDES VENDEURS ET ADMINISTRATEUR
// SYNCHRONISATION FIREBASE
// ========================================================

private fun afficherCommandes() {

    val utilisateur = FirebaseAuth.getInstance().currentUser
    if (utilisateur == null) {
        toast("Votre session a expiré. Veuillez vous reconnecter.")
        afficherConnexion()
        return
    }

    val uid = utilisateur.uid
    val uidAdmin = "1kpZWN50IHhvz4y4OxS60MVjckx1"
    val db = FirebaseFirestore.getInstance()
    val root = layoutBase()

    // IMPORTANT : cet écran est installé UNE SEULE FOIS.
    // Les résultats Firebase remplacent uniquement son contenu.
    fun afficherErreurCommandes(message: String) {
        android.util.Log.e("COMMANDES_VENDEUR", message)
        root.removeAllViews()
        root.addView(titre("📦 Mes commandes"))
        root.addView(
            texte(
                "Les commandes n'ont pas pu être affichées.\n$message",
                15f,
                TEXTE
            )
        )
        root.addView(boutonVert("🔄 Réessayer") {
            afficherCommandes()
        })
    }

    root.addView(titre("📦 Mes commandes"))
    root.addView(texte("Chargement des commandes...", 16f))

    // Ne pas rappeler setContentView(scroll(root)) dans les callbacks :
    // root appartient déjà à ce ScrollView.
    setContentView(scroll(root))

    try {
        val requete = if (uid == uidAdmin) {
            db.collection("Commandes").get()
        } else {
            db.collection("Commandes")
                .whereEqualTo("vendeurId", uid)
                .get()
        }

        requete.addOnSuccessListener { resultat ->
            try {
                root.removeAllViews()
                root.addView(
                    titre(
                        if (uid == uidAdmin) "📦 Toutes les commandes"
                        else "📦 Mes commandes"
                    )
                )

                val liste = resultat.documents.mapNotNull { doc ->
                    try {
                        Commande(
                            id = doc.id,
                            clientId = doc.getString("clientId") ?: "",
                            client = doc.getString("client") ?: "",
                            telephone = doc.getString("telephone") ?: "",
                            adresse = doc.getString("adresse") ?: "",
                            produit = doc.getString("produit") ?: "",
                            montant = doc.get("montant")?.toString() ?: "0",
                            paiement = doc.getString("paiement") ?: "",
                            statut = doc.getString("statut") ?: "Nouvelle",
                            vendeurId = doc.getString("vendeurId") ?: "",
                            dateCommande = when (val date = doc.get("dateCommande")) {
                                is Number -> date.toLong()
                                is com.google.firebase.Timestamp -> date.toDate().time
                                else -> 0L
                            }
                        )
                    } catch (e: Exception) {
                        android.util.Log.e(
                            "COMMANDES_VENDEUR",
                            "Commande ignorée : ${doc.id}",
                            e
                        )
                        null
                    }
                }

                commandes.clear()
                commandes.addAll(liste)

                root.addView(
                    texte(
                        "Nombre de commandes : ${liste.size}",
                        15f,
                        VERT
                    )
                )

                if (liste.isEmpty()) {
                    root.addView(
                        texte(
                            "Aucune commande reçue pour le moment.",
                            18f
                        ).apply {
                            gravity = Gravity.CENTER
                            setPadding(15, 40, 15, 40)
                        }
                    )
                }

                for (commande in liste) {
                    val bloc = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        setPadding(15, 15, 15, 15)
                        setBackgroundColor(Color.WHITE)
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply {
                            setMargins(0, 8, 0, 8)
                        }
                    }

                    val montantNombre = commande.montant
                        .replace(" ", "")
                        .replace(",", ".")
                        .toDoubleOrNull()
                        ?.toInt() ?: 0

                    bloc.addView(
                        texte(
                            """
                            📦 Commande #${commande.id}

                            👤 Client : ${commande.client}

                            📞 Téléphone : ${commande.telephone}

                            📍 Adresse : ${commande.adresse}

                            🛍️ Produits : ${commande.produit}

                            💰 Montant : ${formaterNombre(montantNombre)} FCFA

                            💳 Paiement : ${commande.paiement}

                            📌 Statut : ${commande.statut}
                            """.trimIndent(),
                            16f,
                            TEXTE
                        )
                    )

                    fun modifierStatut(nouveauStatut: String) {
                        db.collection("Commandes")
                            .document(commande.id)
                            .update("statut", nouveauStatut)
                            .addOnSuccessListener {
                                commande.statut = nouveauStatut
                                try {
                                    enregistrerEvenement(
                                        "Commande #${commande.id} : $nouveauStatut"
                                    )
                                } catch (e: Exception) {
                                    android.util.Log.e(
                                        "COMMANDES_VENDEUR",
                                        "Erreur journalisation statut",
                                        e
                                    )
                                }
                                toast("Statut mis à jour")
                                afficherCommandes()
                            }
                            .addOnFailureListener { erreur ->
                                android.util.Log.e(
                                    "COMMANDES_VENDEUR",
                                    "Erreur modification statut",
                                    erreur
                                )
                                toast("Erreur de mise à jour : ${erreur.localizedMessage}")
                            }
                    }

                    bloc.addView(boutonVert("✅ Confirmer") {
                        modifierStatut("Confirmée")
                    })
                    bloc.addView(bouton("📦 Préparer") {
                        modifierStatut("En préparation")
                    })
                    bloc.addView(bouton("🚚 En livraison") {
                        modifierStatut("En livraison")
                    })
                    bloc.addView(boutonVert("✅ Livrée") {
                        modifierStatut("Livrée")
                    })
                    bloc.addView(bouton("❌ Annuler") {
                        modifierStatut("Annulée")
                    })

                    if (commande.statut.trim().equals("Livrée", ignoreCase = true)) {
                        bloc.addView(bouton("🗑️ SUPPRIMER CETTE COMMANDE") {
                            proposerSuppressionCommandeLivree(commande.id) { afficherCommandes() }
                        })
                    }
                    root.addView(bloc)
                }

                // Pas de second setContentView ici.

            } catch (e: Throwable) {
                android.util.Log.e(
                    "COMMANDES_VENDEUR",
                    "Erreur pendant l'affichage des commandes",
                    e
                )
                afficherErreurCommandes(
                    e.message ?: e.javaClass.simpleName
                )
            }
        }.addOnFailureListener { erreur ->
            android.util.Log.e(
                "COMMANDES_VENDEUR",
                "Erreur de lecture Firebase",
                erreur
            )
            afficherErreurCommandes(
                erreur.localizedMessage ?: "Erreur de connexion à Firebase"
            )
        }

    } catch (e: Throwable) {
        android.util.Log.e(
            "COMMANDES_VENDEUR",
            "Erreur au démarrage de l'écran commandes",
            e
        )
        afficherErreurCommandes(
            e.message ?: e.javaClass.simpleName
        )
    }
}

// ========================================================
// 1. LIVRAISONS VENDEUR
// ========================================================

private fun afficherLivraisonsVendeur() {

    val compte = compteActuel()

    if (compte == null) {
        afficherConnexion()
        return
    }

    val uid = FirebaseAuth.getInstance().currentUser?.uid ?: compte.id

    val liste = commandes.filter {
        it.vendeurId == uid &&
        it.statut in listOf(
            "En préparation",
            "En livraison",
            "Livrée"
        )
    }

    val root = layoutBase()

    root.addView(titre("🚚 Mes livraisons"))

    root.addView(texte(
        "Total des livraisons : ${liste.size}",
        17f,
        VERT
    ))

    if (liste.isEmpty()) {
        root.addView(texte(
            "📭 Aucune livraison pour le moment.",
            17f
        ))
    }

    for (commande in liste) {

        val bloc = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 20, 20, 20)
            setBackgroundColor(Color.WHITE)
        }

        bloc.addView(texte(
            """
            📦 Commande #${commande.id}
            👤 Client : ${commande.client}
            📞 Téléphone : ${commande.telephone}
            🛍️ Produit : ${commande.produit}
            💰 Montant : ${commande.montant} FCFA
            📌 Statut : ${commande.statut}
            """.trimIndent(),
            16f
        ))

        if (commande.statut == "En préparation") {
            bloc.addView(boutonVert("🚚 Confirmer départ en livraison") {
                commande.statut = "En livraison"
                sauvegarderCommandes()
                afficherLivraisonsVendeur()
            })
        }

        if (commande.statut == "En livraison") {
            bloc.addView(boutonVert("✅ Confirmer livraison") {
                commande.statut = "Livrée"
                sauvegarderCommandes()

                enregistrerEvenement(
                    "Commande #${commande.id} livrée"
                )

                afficherLivraisonsVendeur()
            })
        }

        root.addView(bloc)
    }

    root.addView(bouton("⬅️ Retour") {
        afficherEspaceVendeur()
    })

    setContentView(scroll(root))
}


private fun afficherEspaceLivreur() {
    val uid = FirebaseAuth.getInstance().currentUser?.uid
    if (uid == null) { afficherConnexion(); return }

    val root = layoutBase()
    root.addView(titre("🚚 ESPACE LIVREUR"))
    root.addView(boutonVert("👤 Mon profil livreur") { afficherProfilLivreur() })
    root.addView(boutonVert("📍 Mes tarifs par quartier") { afficherTarifsLivreur() })
    root.addView(boutonVert("💳 Mon abonnement — 3 000 F/mois") { afficherAbonnementLivreur() })
    root.addView(bouton("🔄 Actualiser") { afficherEspaceLivreur() })
    root.addView(bouton("⬅️ Accueil") { afficherAccueil() })

    val attente = texte("Vérification de votre compte...", 15f)
    root.addView(attente)
    setContentView(scroll(root))
    marquerPagePrincipaleEspace("LIVREUR")

    db.collection("Comptes").document(uid).get()
        .addOnSuccessListener { profil ->
            root.removeView(attente)
            if (!profil.exists()) {
                toast("Profil livreur introuvable.")
                afficherCompte()
                return@addOnSuccessListener
            }
            val roleFirestore = (
                profil.getString("role") ?: profil.getString("type") ?: ""
            ).trim().lowercase(Locale.ROOT)
            if (roleFirestore != "livreur") {
                toast("Accès refusé : ce compte n'est pas un livreur.")
                when (roleFirestore) {
                    "vendeur" -> afficherEspaceVendeur()
                    else -> afficherCompte()
                }
                return@addOnSuccessListener
            }
// Vérification de l'activation du compte livreur
            val actif = profil.getBoolean("valide") == true &&
                profil.getBoolean("abonnementActif") == true &&
                (profil.getLong("dateFinAbonnement") ?: 0L) > System.currentTimeMillis()

            if (!actif) {
                root.addView(texte(
                    "Votre compte livreur n'est pas encore activé ou votre abonnement est expiré.\n\n" +
                    "Abonnement : 3 000 F CFA par mois.\n" +
                    "Faites votre demande de paiement. L'administrateur vérifiera le paiement et activera votre compte. " +
                    "Votre profil ne sera visible chez les vendeurs qu'après cette activation.",
                    16f, VERT
                ))
                return@addOnSuccessListener
            }

            val attenteMissions = texte("Chargement des missions...", 15f)
            root.addView(attenteMissions)
            db.collection("MissionsLivraison").whereEqualTo("livreurId", uid).get()
                .addOnSuccessListener { missions ->
                    root.removeView(attenteMissions)
                    // Une mission attribuée reste active : le livreur doit la traiter
                    // avant de confirmer son départ ou de redevenir disponible.
                    val etatsActifs = listOf(
                        "En attente d'acceptation", "Attribuée", "Acceptée",
                        "Produits récupérés", "En cours"
                    )
                    val missionsAttribuees = missions.documents.filter {
                        (it.getString("statut") ?: "Attribuée") in
                            listOf("En attente d'acceptation", "Attribuée")
                    }
                    val missionsARecuperer = missions.documents.filter {
                        it.getString("statut") == "Acceptée"
                    }
                    val missionsPretes = missions.documents.filter {
                        it.getString("statut") == "Produits récupérés"
                    }
                    val profilDisponible = profil.getBoolean("disponible") == true
                    val dejaEnTournee = profil.getBoolean("enMission") == true

                    root.addView(texte(
                        if (dejaEnTournee) "🔴 STATUT : EN TOURNÉE — tu n'es plus sélectionnable par les vendeurs."
                        else if (profilDisponible) "🟢 STATUT : DISPONIBLE — tu peux recevoir plusieurs commandes."
                        else "🟠 STATUT : INDISPONIBLE",
                        15f, VERT
                    ))

                    if (missions.isEmpty) root.addView(texte("Aucune mission pour le moment.", 16f))

                    if (!dejaEnTournee && missionsPretes.isNotEmpty() &&
                        missionsARecuperer.isEmpty() && missionsAttribuees.isEmpty()) {
                        root.addView(boutonVert("🚚 CONFIRMER MON DÉPART EN LIVRAISON (${missionsPretes.size} commande(s))") {
                            val batch = db.batch()
                            batch.update(db.collection("Comptes").document(uid), mapOf(
                                "disponible" to false,
                                "enMission" to true,
                                "departLivraison" to System.currentTimeMillis()
                            ))
                            missionsPretes.forEach { mission ->
                                val depart = System.currentTimeMillis()
                                batch.update(mission.reference, mapOf(
                                    "statut" to "En cours",
                                    "departLivraison" to depart,
                                    "misAJour" to depart
                                ))
                                val commandeId = mission.getString("commandeId")
                                if (!commandeId.isNullOrBlank()) {
                                    batch.update(
                                        db.collection("Commandes").document(commandeId),
                                        mapOf(
                                            "statut" to "En cours de livraison",
                                            "livreurId" to uid,
                                            "livreurNom" to (mission.getString("livreurNom") ?: ""),
                                            "misAJour" to depart
                                        )
                                    )
                                }
                            }
                            batch.commit()
                                .addOnSuccessListener {
                                    toast("Départ confirmé. Tu es maintenant indisponible pour les vendeurs.")
                                    afficherEspaceLivreur()
                                }
                                .addOnFailureListener { e -> toast("Impossible de confirmer le départ : ${e.localizedMessage}") }
                        })
                    } else if (!dejaEnTournee &&
                        (missionsARecuperer.isNotEmpty() || missionsAttribuees.isNotEmpty())) {
                        root.addView(texte(
                            "Traite d'abord toutes les missions attribuées : accepte-les et confirme la prise de tous les produits avant ton départ.",
                            14f
                        ))
                    }

                    missions.documents.forEach { mission ->
                        val state = mission.getString("statut") ?: "Attribuée"
                        root.addView(texte(
                            "Produit : ${mission.getString("produit") ?: "Commande"}\n" +
                            "Client : ${mission.getString("client") ?: ""}\n" +
                            "Téléphone : ${mission.getString("telephoneClient") ?: ""}\n" +
                            "Adresse : ${mission.getString("adresse") ?: ""}\nStatut : $state",
                            15f, VERT
                        ))
                        fun updateState(value: String) {
                            val maintenant = System.currentTimeMillis()
                            val commandeId = mission.getString("commandeId")
                            val batch = db.batch()
                            batch.update(
                                mission.reference,
                                mapOf("statut" to value, "misAJour" to maintenant)
                            )
                            if (!commandeId.isNullOrBlank()) {
                                val statutCommande = when (value) {
                                    "Acceptée" -> "Acceptée par le livreur"
                                    "Produits récupérés" -> "Produits récupérés"
                                    else -> value
                                }
                                batch.update(
                                    db.collection("Commandes").document(commandeId),
                                    mapOf(
                                        "statut" to statutCommande,
                                        "livreurId" to uid,
                                        "livreurNom" to (mission.getString("livreurNom") ?: ""),
                                        "misAJour" to maintenant
                                    )
                                )
                            }
                            batch.commit()
                                .addOnSuccessListener {
                                    toast("Mission : $value")
                                    afficherEspaceLivreur()
                                }
                                .addOnFailureListener { e ->
                                    Log.e("MISSION_LIVREUR", "Mise à jour mission/commande impossible", e)
                                    toast("Mise à jour refusée : ${e.localizedMessage}")
                                }
                        }
                        fun refuserMission() {
                            AlertDialog.Builder(this)
                                .setTitle("Refuser cette commande ?")
                                .setMessage("La commande sera remise à disposition pour une nouvelle attribution.")
                                .setNegativeButton("ANNULER", null)
                                .setPositiveButton("OUI, REFUSER") { _, _ ->
                                    val maintenant = System.currentTimeMillis()
                                    val commandeId = mission.getString("commandeId")
                                    val batch = db.batch()
                                    batch.update(
                                        mission.reference,
                                        mapOf(
                                            "statut" to "Refusée",
                                            "motifRefus" to "Refusée par le livreur",
                                            "misAJour" to maintenant
                                        )
                                    )
                                    if (!commandeId.isNullOrBlank()) {
                                        batch.update(
                                            db.collection("Commandes").document(commandeId),
                                            mapOf(
                                                "statut" to "Nouvelle",
                                                "livreurId" to "",
                                                "livreurNom" to "",
                                                "livreurTelephone" to "",
                                                "misAJour" to maintenant
                                            )
                                        )
                                    }
                                    batch.commit()
                                        .addOnSuccessListener {
                                            toast("Commande refusée. Elle peut être attribuée à un autre livreur.")
                                            afficherEspaceLivreur()
                                        }
                                        .addOnFailureListener { e ->
                                            Log.e("MISSION_LIVREUR", "Refus de mission impossible", e)
                                            toast("Refus impossible : ${e.localizedMessage}")
                                        }
                                }
                                .show()
                        }
                        when (state) {
                            "En attente d'acceptation", "Attribuée" -> {
                                root.addView(boutonVert("✅ ACCEPTER LA COMMANDE") {
                                    AlertDialog.Builder(this)
                                        .setTitle("Accepter cette commande ?")
                                        .setMessage("Confirme que tu peux prendre en charge cette livraison.")
                                        .setNegativeButton("ANNULER", null)
                                        .setPositiveButton("ACCEPTER") { _, _ -> updateState("Acceptée") }
                                        .show()
                                })
                                root.addView(bouton("❌ REFUSER LA COMMANDE") { refuserMission() })
                            }
                            "Acceptée" -> root.addView(boutonVert("Confirmer la prise des produits") { updateState("Produits récupérés") })
                            "Produits récupérés" -> root.addView(texte("🟢 Produit récupéré — en attente de la confirmation du départ groupé.", 13f))
                            "En cours" -> root.addView(boutonVert("✅ Confirmer la livraison") {
                                val maintenant = System.currentTimeMillis()
                                val commandeId = mission.getString("commandeId")
                                val batchLivraison = db.batch()

                                // La mission du livreur et la commande client/vendeur
                                // doivent recevoir le même statut dans une seule opération.
                                batchLivraison.update(
                                    mission.reference,
                                    mapOf("statut" to "Livrée", "misAJour" to maintenant, "dateLivraison" to maintenant)
                                )

                                if (!commandeId.isNullOrBlank()) {
                                    val commandeRef = db.collection("Commandes").document(commandeId)
                                    batchLivraison.update(
                                        commandeRef,
                                        mapOf(
                                            "statut" to "Livrée",
                                            "livreurId" to uid,
                                            "livreurNom" to (mission.getString("livreurNom") ?: ""),
                                            "dateLivraison" to maintenant,
                                            "misAJour" to maintenant
                                        )
                                    )
                                }

                                batchLivraison.commit().addOnSuccessListener {
                                    if (commandeId.isNullOrBlank()) {
                                        toast("Mission livrée, mais identifiant de commande absent : le statut de la commande n'a pas pu être synchronisé.")
                                    }
                                    db.collection("MissionsLivraison")
                                        .whereEqualTo("livreurId", uid)
                                        .get()
                                        .addOnSuccessListener { toutes ->
                                            val autresActives = toutes.documents.any { autre ->
                                                autre.id != mission.id &&
                                                (autre.getString("statut") ?: "") in etatsActifs
                                            }
                                            if (!autresActives) {
                                                db.collection("Comptes").document(uid).update(
                                                    "disponible", true,
                                                    "enMission", false
                                                ).addOnSuccessListener {
                                                    toast("Livraison terminée. Tu es de nouveau disponible.")
                                                    afficherEspaceLivreur()
                                                }
                                            } else {
                                                toast("Livraison confirmée. Il reste d'autres livraisons dans ta tournée.")
                                                afficherEspaceLivreur()
                                            }
                                        }
                                        .addOnFailureListener { e ->
                                            toast("Livraison enregistrée, mais vérification du statut impossible : ${e.localizedMessage}")
                                        }
                                }.addOnFailureListener { e -> toast("Erreur : ${e.localizedMessage}") }
                            })
                        }
                    }
                }
                .addOnFailureListener { e ->
                    root.removeView(attenteMissions)
                    root.addView(texte("Erreur : ${e.localizedMessage}", 14f))
                }
        }
        .addOnFailureListener { e ->
            root.removeView(attente)
            root.addView(texte("Erreur : ${e.localizedMessage}", 14f))
        }
}

// ========================================================
// ESPACE LIVREUR : PROFIL, TARIFS ET ABONNEMENT
// ========================================================

private fun afficherProfilLivreur() {
    val uid = FirebaseAuth.getInstance().currentUser?.uid
    if (uid == null) { afficherConnexion(); return }
    val root = layoutBase()
    root.addView(titre("👤 MON PROFIL LIVREUR"))
    root.addView(bouton("Actualiser") { afficherProfilLivreur() })
    setContentView(scroll(root))
    db.collection("Comptes").document(uid).get()
        .addOnSuccessListener { doc ->
            if (!doc.exists()) {
                root.addView(texte("Profil introuvable.", 15f))
                return@addOnSuccessListener
            }
            val fin = doc.getLong("dateFinAbonnement") ?: 0L
            val actif = doc.getBoolean("valide") == true &&
                doc.getBoolean("abonnementActif") == true &&
                fin > System.currentTimeMillis()
            root.addView(texte(
                "Nom : ${doc.getString("nom") ?: ""}\n" +
                "Téléphone : ${doc.getString("telephone") ?: ""}\n" +
                "Pays : ${doc.getString("pays") ?: ""}\n" +
                "Ville : ${doc.getString("ville") ?: ""}\n" +
                "Commune : ${doc.getString("commune") ?: ""}\n" +
                "Quartier : ${doc.getString("quartier") ?: ""}\n" +
                "Adresse : ${doc.getString("adressePrecise") ?: doc.getString("adresse") ?: ""}\n\n" +
                "Validation administrateur : ${if (doc.getBoolean("valide") == true) "Validé" else "En attente"}\n" +
                "Abonnement : ${if (actif) "Actif" else "Inactif"}",
                16f, VERT
            ))
            val photoProfilUrl = doc.getString("photoProfilLivreurUrl") ?: ""
            root.addView(texte("📸 PHOTO DE PROFIL DU LIVREUR", 16f, VERT))
            root.addView(texte(
                if (photoProfilUrl.isNotBlank()) "Photo de profil enregistrée. Tu peux la remplacer."
                else "Ajoute une photo claire de ton visage. Les vendeurs pourront la voir avant de choisir un livreur.",
                14f
            ))
            val apercuProfil = ImageView(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, 360
                )
                scaleType = ImageView.ScaleType.CENTER_CROP
                setBackgroundColor(Color.rgb(245, 245, 245))
                contentDescription = "Photo de profil du livreur"
            }
            root.addView(apercuProfil)
            if (photoProfilUrl.isNotBlank()) chargerImageProduit(apercuProfil, photoProfilUrl)
            else if (photoProfilLivreurChemin.isNotBlank()) chargerImageProduit(apercuProfil, photoProfilLivreurChemin)
            root.addView(boutonVert("📷 Ajouter / remplacer ma photo de profil") {
                val intention = Intent(Intent.ACTION_GET_CONTENT).apply { type = "image/*" }
                startActivityForResult(Intent.createChooser(intention, "Choisir la photo de profil"), LIVRET_LIVREUR_REQUEST)
            })
            root.addView(boutonVert("💾 Enregistrer ma photo de profil") {
                if (photoProfilLivreurChemin.isBlank()) {
                    toast(if (photoProfilUrl.isBlank()) "Choisis d'abord une photo de profil." else "Ta photo de profil est déjà enregistrée.")
                    return@boutonVert
                }
                toast("Envoi de la photo de profil...")
                Thread {
                    try {
                        val urlProfil = envoyerPhotoCloudinary(photoProfilLivreurChemin)
                        runOnUiThread {
                            db.collection("Comptes").document(uid)
                                .update("photoProfilLivreurUrl", urlProfil)
                                .addOnSuccessListener {
                                    photoProfilLivreurChemin = ""
                                    toast("Photo de profil enregistrée. Elle sera visible par les vendeurs.")
                                    afficherProfilLivreur()
                                }
                                .addOnFailureListener { e -> toast("Enregistrement impossible : ${e.localizedMessage}") }
                        }
                    } catch (e: Exception) {
                        runOnUiThread { toast("Envoi de la photo impossible : ${e.localizedMessage}") }
                    }
                }.start()
            })
            root.addView(boutonVert("Modifier mon adresse") {
                val pays = EditText(this).apply { hint = "Pays"; setText(doc.getString("pays") ?: "") }
                val ville = EditText(this).apply { hint = "Ville"; setText(doc.getString("ville") ?: "") }
                val commune = EditText(this).apply { hint = "Commune"; setText(doc.getString("commune") ?: "") }
                val quartier = EditText(this).apply { hint = "Quartier"; setText(doc.getString("quartier") ?: "") }
                val precise = EditText(this).apply { hint = "Adresse précise"; setText(doc.getString("adressePrecise") ?: "") }
                val form = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(24, 8, 24, 8)
                    addView(pays); addView(ville); addView(commune); addView(quartier); addView(precise)
                }
                android.app.AlertDialog.Builder(this)
                    .setTitle("Adresse physique")
                    .setView(form)
                    .setNegativeButton("Annuler", null)
                    .setPositiveButton("Enregistrer") { _, _ ->
                        val p = pays.text.toString().trim()
                        val v = ville.text.toString().trim()
                        val co = commune.text.toString().trim()
                        val q = quartier.text.toString().trim()
                        val ap = precise.text.toString().trim()
                        if (listOf(p, v, co, q, ap).any { it.isBlank() }) {
                            toast("Tous les champs d'adresse sont obligatoires")
                            return@setPositiveButton
                        }
                        val adresseComplete = listOf(p, v, co, q, ap).joinToString(", ")
                        db.collection("Comptes").document(uid).update(
                            mapOf("pays" to p, "ville" to v, "commune" to co,
                                "quartier" to q, "adressePrecise" to ap, "adresse" to adresseComplete)
                        ).addOnSuccessListener { toast("Adresse mise à jour"); afficherEnRemplacantEcran { afficherProfilLivreur() } }
                            .addOnFailureListener { e -> toast("Erreur : ${e.localizedMessage}") }
                    }.show()
            })
            root.addView(boutonVert("Voir mes tarifs de livraison") { afficherTarifsLivreur() })
            root.addView(boutonVert("Gérer mon abonnement") { afficherAbonnementLivreur() })
        }
        .addOnFailureListener { e -> root.addView(texte("Erreur : ${e.localizedMessage}", 14f)) }
}

private fun afficherTarifsLivreur() {
    val uid = FirebaseAuth.getInstance().currentUser?.uid
    if (uid == null) { afficherConnexion(); return }
    val root = layoutBase()
    root.addView(titre("📍 MES TARIFS PAR QUARTIER"))
    root.addView(texte("Indique le prix que tu souhaites demander pour livrer dans chaque quartier. Exemple : Issia — Quartier A — 500 F CFA.", 15f))
    val ville = EditText(this).apply { hint = "Ville (ex. Issia)" }
    val quartier = EditText(this).apply { hint = "Quartier de destination" }
    val prix = EditText(this).apply {
        hint = "Prix de livraison en FCFA"
        inputType = android.text.InputType.TYPE_CLASS_NUMBER
    }
    root.addView(ville); root.addView(quartier); root.addView(prix)
    root.addView(boutonVert("💾 Enregistrer ce tarif") {
        val v = ville.text.toString().trim()
        val q = quartier.text.toString().trim()
        val p = prix.text.toString().trim().toLongOrNull()
        if (v.isBlank() || q.isBlank() || p == null || p <= 0L) {
            toast("Saisis une ville, un quartier et un prix valide")
            return@boutonVert
        }
        val data = hashMapOf<String, Any>(
            "livreurId" to uid,
            "ville" to v,
            "quartier" to q,
            "prix" to p,
            "actif" to true,
            "misAJour" to System.currentTimeMillis()
        )
        db.collection("TarifsLivreur").add(data)
            .addOnSuccessListener {
                toast("Tarif enregistré")
                ville.text.clear(); quartier.text.clear(); prix.text.clear()
                afficherEnRemplacantEcran { afficherTarifsLivreur() }
            }
            .addOnFailureListener { e -> toast("Erreur : ${e.localizedMessage}") }
    })
    root.addView(texte("Mes tarifs enregistrés", 18f, VERT))
    val attente = texte("Chargement des tarifs...", 14f)
    root.addView(attente)
    db.collection("TarifsLivreur").whereEqualTo("livreurId", uid).get()
        .addOnSuccessListener { result ->
            root.removeView(attente)
            if (result.isEmpty) root.addView(texte("Aucun tarif enregistré.", 14f))
            result.documents.forEach { doc ->
                val label = "${doc.getString("ville") ?: ""} — ${doc.getString("quartier") ?: ""} : ${doc.getLong("prix") ?: 0L} F CFA"
                root.addView(texte(label, 15f, VERT))
                root.addView(bouton("Supprimer ce tarif") {
                    doc.reference.delete()
                        .addOnSuccessListener { toast("Tarif supprimé"); afficherTarifsLivreur() }
                        .addOnFailureListener { e -> toast("Erreur : ${e.localizedMessage}") }
                })
            }
        }
        .addOnFailureListener { e -> root.removeView(attente); root.addView(texte("Erreur : ${e.localizedMessage}", 14f)) }
    root.addView(bouton("⬅ Retour à mon espace") { afficherEspaceLivreur() })
    setContentView(scroll(root))
}

private fun afficherAbonnementLivreur() {
    val uid = FirebaseAuth.getInstance().currentUser?.uid
    if (uid == null) { afficherConnexion(); return }
    val root = layoutBase()
    root.addView(titre("💳 ABONNEMENT LIVREUR"))
    root.addView(texte("Abonnement mensuel : 3 000 F CFA.\nTon compte sera visible par les vendeurs uniquement après vérification du paiement et activation par l'administrateur.", 17f, VERT))
    root.addView(boutonVert("🟠 Demander l'activation — Orange Money / Wave") {
        enregistrerDemandeAbonnementLivreur("ORANGE_WAVE")
    })
    root.addView(boutonVert("🟡 Demander l'activation — MTN Mobile Money") {
        enregistrerDemandeAbonnementLivreur("MTN")
    })
    val statut = texte("Vérification de l'abonnement...", 15f)
    root.addView(statut)
    db.collection("Comptes").document(uid).get()
        .addOnSuccessListener { doc ->
            val fin = doc.getLong("dateFinAbonnement") ?: 0L
            val actif = doc.getBoolean("abonnementActif") == true && fin > System.currentTimeMillis()
            statut.text = "Statut : ${if (actif) "Actif" else "En attente / expiré"}\n" +
                "Validation du profil : ${if (doc.getBoolean("valide") == true) "Validé" else "En attente"}" +
                if (fin > 0L) "\nFin d'abonnement : ${java.text.DateFormat.getDateInstance().format(java.util.Date(fin))}" else ""
        }
        .addOnFailureListener { e -> statut.text = "Erreur : ${e.localizedMessage}" }
    root.addView(bouton("Retour à mon espace") { afficherEspaceLivreur() })
    setContentView(scroll(root))
}

private fun enregistrerDemandeAbonnementLivreur(moyenPaiement: String) {
    val uid = FirebaseAuth.getInstance().currentUser?.uid
    if (uid.isNullOrBlank()) { afficherConnexion(); return }
    db.collection("Comptes").document(uid).get()
        .addOnSuccessListener { profil ->
            if (!profil.exists()) { toast("Profil livreur introuvable"); return@addOnSuccessListener }
            val data = hashMapOf<String, Any>(
                "typeCompte" to "livreur",
                "livreurId" to uid,
                "nomLivreur" to (profil.getString("nom") ?: "Livreur"),
                "telephone" to (profil.getString("telephone") ?: ""),
                "formuleMois" to 1,
                "montant" to 3000,
                "moyenPaiement" to moyenPaiement,
                "statut" to "en_attente",
                "dateDemande" to com.google.firebase.firestore.FieldValue.serverTimestamp()
            )
            db.collection("PaiementsAbonnement").add(data)
                .addOnSuccessListener { demande ->
                    val nom = profil.getString("nom") ?: "Livreur"
                    db.collection("NotificationsAdmin").add(hashMapOf(
                        "titre" to "Nouvelle demande d'abonnement livreur",
                        "message" to "$nom demande l'activation de son abonnement livreur de 3 000 F CFA.",
                        "livreurId" to uid,
                        "demandeId" to demande.id,
                        "date" to com.google.firebase.firestore.FieldValue.serverTimestamp(),
                        "lu" to false
                    ))
                    enregistrerEvenement("Demande d'abonnement livreur — $nom — 3 000 F CFA")
                    toast("Demande envoyée. L'administrateur doit vérifier le paiement.")
                    if (moyenPaiement == "ORANGE_WAVE") appelerNumero(ORANGE_WAVE) else appelerNumero(MTN)
                }
                .addOnFailureListener { e -> toast("Erreur : ${e.localizedMessage}") }
        }
        .addOnFailureListener { e -> toast("Erreur : ${e.localizedMessage}") }
}

private fun activerAbonnementLivreur(demandeId: String, livreurId: String) {
    val adminUid = "1kpZWN50IHhvz4y4OxS60MVjckx1"
    if (FirebaseAuth.getInstance().currentUser?.uid != adminUid) {
        toast("Accès réservé à l'administrateur")
        return
    }
    val demandeRef = db.collection("PaiementsAbonnement").document(demandeId)
    val compteRef = db.collection("Comptes").document(livreurId)
    val debut = System.currentTimeMillis()
    val calendrier = java.util.Calendar.getInstance().apply {
        timeInMillis = debut
        add(java.util.Calendar.MONTH, 1)
    }
    val fin = calendrier.timeInMillis
    db.runTransaction { transaction ->
        val demande = transaction.get(demandeRef)
        val compte = transaction.get(compteRef)
        if (!demande.exists() || !compte.exists()) throw Exception("Demande ou profil introuvable")
        if (demande.getString("typeCompte") != "livreur" ||
            demande.getString("livreurId") != livreurId ||
            demande.getString("statut") != "en_attente" ||
            (demande.get("montant") as? Number)?.toLong() != 3000L) {
            throw Exception("Demande de paiement invalide ou déjà traitée")
        }
        transaction.update(compteRef, mapOf(
            "valide" to true,
            "abonnementActif" to true,
            "dateDebutAbonnement" to debut,
            "dateFinAbonnement" to fin,
            "formuleAbonnement" to 1,
            "disponible" to true,
            "enMission" to false
        ))
        transaction.update(demandeRef, mapOf(
            "statut" to "valide",
            "dateValidation" to com.google.firebase.firestore.FieldValue.serverTimestamp()
        ))
        null
    }.addOnSuccessListener {
        db.collection("NotificationsAdmin").add(hashMapOf(
            "titre" to "Abonnement livreur activé",
            "message" to "L'abonnement du livreur a été activé.",
            "livreurId" to livreurId,
            "date" to com.google.firebase.firestore.FieldValue.serverTimestamp(),
            "lu" to false
        ))
        toast("Livreur activé pour un mois.")
        afficherDemandesAbonnementLivreurAdmin()
    }.addOnFailureListener { e -> toast("Activation impossible : ${e.localizedMessage}") }
}

private fun afficherDemandesAbonnementLivreurAdmin() {
    val adminUid = "1kpZWN50IHhvz4y4OxS60MVjckx1"
    if (FirebaseAuth.getInstance().currentUser?.uid != adminUid) { afficherConnexionAdmin(); return }
    val root = layoutBase()
    root.addView(titre("💳 ABONNEMENTS DES LIVREURS"))
    root.addView(bouton("Administration") { afficherAdministration() })
    val attente = texte("Chargement des demandes...", 15f)
    root.addView(attente)
    setContentView(scroll(root))
    db.collection("PaiementsAbonnement").whereEqualTo("typeCompte", "livreur").get()
        .addOnSuccessListener { result ->
            root.removeView(attente)
            val demandes = result.documents.filter { it.getString("statut") == "en_attente" }
            if (demandes.isEmpty()) root.addView(texte("Aucune demande d'abonnement livreur en attente.", 15f))
            demandes.forEach { demande ->
                val id = demande.getString("livreurId") ?: ""
                val nom = demande.getString("nomLivreur") ?: "Livreur"
                val telephone = demande.getString("telephone") ?: ""
                root.addView(texte(
                    "$nom\nTéléphone : $telephone\nMontant : 3 000 F CFA\nMoyen : ${demande.getString("moyenPaiement") ?: ""}",
                    16f, VERT
                ))
                root.addView(boutonVert("✅ Confirmer le paiement et activer ce livreur") {
                    activerAbonnementLivreur(demande.id, id)
                })
            }
        }
        .addOnFailureListener { e -> root.removeView(attente); root.addView(texte("Erreur : ${e.localizedMessage}", 14f)) }
}

private fun afficherDetailsLivreurVendeur(driver: com.google.firebase.firestore.DocumentSnapshot) {
    val root = layoutBase()
    val name = driver.getString("nom") ?: "Livreur"
    root.addView(titre("👤 PROFIL DU LIVREUR"))
    root.addView(bouton("⬅ Retour à la liste") { afficherGestionLivreursVendeur() })
    val photoUrl = driver.getString("photoProfilLivreurUrl") ?: ""
    val photo = ImageView(this).apply {
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 420
        )
        scaleType = ImageView.ScaleType.CENTER_CROP
        setBackgroundColor(Color.rgb(242, 242, 242))
        contentDescription = "Photo de profil de $name"
    }
    root.addView(photo)
    if (photoUrl.isNotBlank()) chargerImageProduit(photo, photoUrl)
    else root.addView(texte("Photo de profil non encore ajoutée.", 14f))
    root.addView(texte(
        "Nom : $name\nTéléphone : ${driver.getString("telephone") ?: "Non renseigné"}\n" +
        "E-mail : ${driver.getString("email") ?: "Non renseigné"}\n" +
        "Pays : ${driver.getString("pays") ?: ""}\n" +
        "Ville : ${driver.getString("ville") ?: ""}\n" +
        "Commune : ${driver.getString("commune") ?: ""}\n" +
        "Quartier : ${driver.getString("quartier") ?: ""}\n" +
        "Adresse : ${driver.getString("adressePrecise") ?: driver.getString("adresse") ?: "Non renseignée"}",
        16f, VERT
    ))
    root.addView(texte("📍 TARIFS DE LIVRAISON PAR QUARTIER", 17f, VERT))
    val attente = texte("Chargement des tarifs...", 14f)
    root.addView(attente)
    db.collection("TarifsLivreur")
        .whereEqualTo("livreurId", driver.id)
        .whereEqualTo("actif", true)
        .get()
        .addOnSuccessListener { tarifs ->
            root.removeView(attente)
            if (tarifs.isEmpty) {
                root.addView(texte("Aucun tarif renseigné pour le moment.", 14f))
            } else {
                tarifs.documents.forEach { tarif ->
                    root.addView(texte(
                        "${tarif.getString("ville") ?: ""} — ${tarif.getString("quartier") ?: ""} : ${tarif.getLong("prix") ?: 0L} F CFA",
                        15f
                    ))
                }
            }
        }
        .addOnFailureListener { e ->
            root.removeView(attente)
            root.addView(texte("Impossible de charger les tarifs : ${e.localizedMessage}", 14f, Color.RED))
        }
    root.addView(boutonVert("Contacter sur WhatsApp") {
        val numero = (driver.getString("telephone") ?: "").filter { it.isDigit() }
        if (numero.isBlank()) toast("Numéro non renseigné.")
        else startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$numero")))
    })
    setContentView(scroll(root))
}

private fun afficherGestionLivreursVendeur() {
    val vendeur = compteActuel()
    val vendeurId = FirebaseAuth.getInstance().currentUser?.uid ?: vendeur?.id
    if (vendeurId == null) { afficherConnexion(); return }
    val root = layoutBase()
    root.addView(titre("🚚 GESTION DES LIVREURS"))
    root.addView(bouton("Retour vendeur") { afficherEspaceVendeur() })
    root.addView(boutonVert("📋 SUIVRE MES LIVRAISONS") { afficherSuiviLivraisonsVendeur(vendeurId) })
    val attente = texte("Recherche des livreurs disponibles...", 15f)
    root.addView(attente)
    setContentView(scroll(root))
    // La requête applique les mêmes critères que les règles Firestore.
    // Seuls les profils livreurs réellement disponibles sont renvoyés.
    db.collection("Comptes")
        .whereEqualTo("role", "livreur")
        .whereEqualTo("valide", true)
        .whereEqualTo("abonnementActif", true)
        .whereEqualTo("disponible", true)
        .whereEqualTo("enMission", false)
        .whereGreaterThan("dateFinAbonnement", System.currentTimeMillis())
        .get()
        .addOnSuccessListener { result ->
            if (isFinishing || isDestroyed) return@addOnSuccessListener
            root.removeView(attente)
            val maintenant = System.currentTimeMillis()
            val valides = result.documents.filter { profil ->
                val role = (profil.getString("role") ?: profil.getString("type") ?: "")
                    .trim().equals("livreur", ignoreCase = true)
                role &&
                    profil.getBoolean("valide") == true &&
                    profil.getBoolean("abonnementActif") == true &&
                    profil.getBoolean("disponible") == true &&
                    (profil.getLong("dateFinAbonnement") ?: 0L) > maintenant
            }
            if (valides.isEmpty()) root.addView(texte("Aucun livreur activé et disponible.", 15f))
            valides.forEach { driver ->
                val name = driver.getString("nom") ?: "Livreur"
                val phone = driver.getString("telephone") ?: "Téléphone absent"
                val villeLivreur = driver.getString("ville") ?: ""
                val communeLivreur = driver.getString("commune") ?: ""
                val quartierLivreur = driver.getString("quartier") ?: ""
                val adresseLivreur = listOf(villeLivreur, communeLivreur, quartierLivreur)
                    .filter { it.isNotBlank() }.joinToString(" • ")
                val carteLivreur = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(16, 14, 16, 14)
                    setBackgroundColor(Color.WHITE)
                    elevation = 3f
                }
                val photoProfilUrl = driver.getString("photoProfilLivreurUrl") ?: ""
                val photoLivreur = ImageView(this).apply {
                    layoutParams = LinearLayout.LayoutParams(180, 180).apply {
                        gravity = Gravity.CENTER_HORIZONTAL
                    }
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    contentDescription = "Photo de profil de $name. Toucher pour voir le profil complet."
                    setBackgroundColor(Color.rgb(240, 240, 240))
                    setOnClickListener { afficherDetailsLivreurVendeur(driver) }
                }
                carteLivreur.addView(photoLivreur)
                if (photoProfilUrl.isNotBlank()) chargerImageProduit(photoLivreur, photoProfilUrl)
                carteLivreur.addView(texte("🚚 $name", 17f, VERT))
                carteLivreur.addView(texte("📞 $phone", 14f))
                if (adresseLivreur.isNotBlank()) {
                    carteLivreur.addView(texte("📍 Zone principale : $adresseLivreur", 14f))
                }
                carteLivreur.addView(boutonVert("Voir le profil complet et les tarifs") {
                    afficherDetailsLivreurVendeur(driver)
                })
                carteLivreur.addView(boutonVert("Contacter ce livreur sur WhatsApp") {
                    val numero = phone.filter { it.isDigit() }
                    if (numero.isBlank()) {
                        toast("Numéro WhatsApp non renseigné pour ce livreur.")
                    } else {
                        try {
                            val lien = "https://wa.me/$numero"
                            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(lien)))
                        } catch (e: Exception) {
                            toast("Impossible d'ouvrir WhatsApp : ${e.localizedMessage}")
                        }
                    }
                })
                root.addView(carteLivreur)
                val tarifsAttente = texte("Chargement des tarifs...", 13f)
                root.addView(tarifsAttente)
                db.collection("TarifsLivreur")
                    .whereEqualTo("livreurId", driver.id)
                    .whereEqualTo("actif", true)
                    .get()
                    .addOnSuccessListener { tarifs ->
                        if (isFinishing || isDestroyed) return@addOnSuccessListener
                        root.removeView(tarifsAttente)
                        if (tarifs.isEmpty) {
                            root.addView(texte("Aucun tarif de quartier renseigné.", 13f))
                        } else {
                            val lignesTarifs = tarifs.documents.map {
                                "${it.getString("ville") ?: ""} — ${it.getString("quartier") ?: ""} : ${it.getLong("prix") ?: 0L} F CFA"
                            }
                            root.addView(texte("Tarifs :\n" + lignesTarifs.joinToString("\n"), 14f))
                        }
                    }
                    .addOnFailureListener { e ->
                        Log.e("TARIFS_LIVREUR", "Échec du chargement des tarifs pour le livreur ${driver.id}", e)
                        if (isFinishing || isDestroyed) return@addOnFailureListener
                        root.removeView(tarifsAttente)
                        root.addView(texte(
                            "Impossible de charger les tarifs de $name. Détail : ${e.localizedMessage ?: e.javaClass.simpleName}",
                            13f,
                            Color.RED
                        ))
                    }
                root.addView(boutonVert("Attribuer une commande à $name") {
                    afficherCommandesAAttribuer(vendeurId, vendeur?.nom ?: "Vendeur", driver.id, name, phone)
                })
            }
        }
        .addOnFailureListener { e ->
            Log.e("GESTION_LIVREURS_VENDEUR", "Échec du chargement des livreurs", e)
            root.removeView(attente)
            root.addView(texte("Impossible de charger les livreurs. Vérifiez les autorisations Firestore.", 14f, Color.RED))
            root.addView(texte("Détail : ${e.localizedMessage ?: e.javaClass.simpleName}", 13f, TEXTE))
            root.addView(boutonVert("🔄 RÉESSAYER") { afficherGestionLivreursVendeur() })
        }
}

private fun afficherSuiviLivraisonsVendeur(vendeurId: String) {
    val root = layoutBase()
    root.addView(titre("📋 SUIVI DE MES LIVRAISONS"))
    root.addView(bouton("⬅ Retour à la gestion des livreurs") { afficherGestionLivreursVendeur() })
    root.addView(boutonVert("🔄 Actualiser les livraisons") { afficherSuiviLivraisonsVendeur(vendeurId) })
    val attente = texte("Chargement des missions de livraison...", 15f)
    root.addView(attente)
    setContentView(scroll(root))

    db.collection("MissionsLivraison")
        .whereEqualTo("vendeurId", vendeurId)
        .get()
        .addOnSuccessListener { result ->
            if (isFinishing || isDestroyed) return@addOnSuccessListener
            root.removeView(attente)
            val missions = result.documents.sortedByDescending {
                it.getLong("creeLe") ?: it.getLong("misAJour") ?: 0L
            }
            if (missions.isEmpty()) {
                root.addView(texte("Aucune livraison attribuée pour le moment. Lorsqu'une commande sera confiée à un livreur, son suivi apparaîtra ici.", 15f))
                return@addOnSuccessListener
            }

            missions.forEach { mission ->
                val produit = mission.getString("produit") ?: "Commande"
                val client = mission.getString("client") ?: "Client"
                val telephoneClient = mission.getString("telephoneClient") ?: "Non renseigné"
                val adresse = mission.getString("adresse") ?: "Adresse non renseignée"
                val livreur = mission.getString("livreurNom") ?: "Livreur non renseigné"
                val telephoneLivreur = mission.getString("livreurTelephone") ?: "Non renseigné"
                val statut = mission.getString("statut") ?: "Statut inconnu"
                val commandeId = mission.getString("commandeId") ?: ""

                val carte = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(18, 14, 18, 14)
                    setBackgroundColor(Color.WHITE)
                    elevation = 3f
                }
                carte.addView(texte("📦 $produit", 17f, VERT))
                carte.addView(texte("Client : $client\nTéléphone client : $telephoneClient\nAdresse : $adresse", 14f))
                carte.addView(texte("🚚 Livreur : $livreur\nTéléphone livreur : $telephoneLivreur", 14f))
                carte.addView(texte("ÉTAT DE LA LIVRAISON : $statut", 15f, VERT))
                if (commandeId.isNotBlank()) {
                    carte.addView(texte("Référence commande : $commandeId", 12f))
                }
                root.addView(carte, LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    setMargins(10, 8, 10, 8)
                })
            }
        }
        .addOnFailureListener { erreur ->
            Log.e("SUIVI_LIVRAISONS_VENDEUR", "Chargement des missions impossible", erreur)
            root.removeView(attente)
            root.addView(texte("Impossible de charger les livraisons. Vérifiez les règles Firestore et la connexion Internet.", 14f, Color.RED))
            root.addView(texte("Détail : ${erreur.localizedMessage ?: erreur.javaClass.simpleName}", 13f))
            root.addView(boutonVert("Réessayer") { afficherSuiviLivraisonsVendeur(vendeurId) })
        }
}

private fun afficherCommandesAAttribuer(
    vendeurId: String,
    vendeurNom: String,
    driverId: String,
    driverName: String,
    driverPhone: String
) {
    val root = layoutBase()
    root.addView(titre("COMMANDES À ATTRIBUER"))
    root.addView(bouton("Retour") { afficherGestionLivreursVendeur() })
    root.addView(texte("Livreur sélectionné : $driverName — $driverPhone", 15f, VERT))
    val attente = texte("Chargement...", 15f)
    root.addView(attente)
    setContentView(scroll(root))

    db.collection("Commandes").whereEqualTo("vendeurId", vendeurId).get()
        .addOnSuccessListener { result ->
            if (isFinishing || isDestroyed) return@addOnSuccessListener
            root.removeView(attente)
            val pending = result.documents.filter { doc ->
                val state = doc.getString("statut") ?: "Nouvelle"
                state !in listOf(
                    "Livrée", "Annulée", "Attribuée au livreur",
                    "En attente d'acceptation du livreur",
                    "Acceptée par le livreur", "Produits récupérés",
                    "En cours de livraison"
                )
            }
            if (pending.isEmpty()) {
                root.addView(texte("Aucune commande disponible à attribuer.", 15f))
            }

            pending.forEach { order ->
                val product = order.getString("produit") ?: "Commande"
                val client = order.getString("client") ?: "Client"
                val phone = order.getString("telephone") ?: "Non renseigné"
                val address = order.getString("adresse") ?: "Adresse non renseignée"
                val amount = order.getString("montant") ?: order.get("montant")?.toString() ?: "0"
                val payment = order.getString("paiement") ?: "Non précisé"

                val carte = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(14, 12, 14, 12)
                    setBackgroundColor(Color.WHITE)
                    elevation = 2f
                }
                carte.addView(texte("📦 $product", 17f, VERT))
                carte.addView(texte(
                    "Client : $client\nTéléphone : $phone\nAdresse : $address\nMontant : $amount F CFA\nPaiement : $payment",
                    14f
                ))
                carte.addView(boutonVert("ATTRIBUER À $driverName") {
                    AlertDialog.Builder(this)
                        .setTitle("Confirmer l'attribution")
                        .setMessage(
                            "Commande : $product\nClient : $client\nLivreur : $driverName\n\n" +
                            "La commande sera envoyée dans l'espace du livreur. " +
                            "Il devra l'accepter ou la refuser avant de commencer la livraison."
                        )
                        .setNegativeButton("ANNULER", null)
                        .setPositiveButton("CONFIRMER ET ENVOYER") { _, _ ->
                            val commandeRef = order.reference
                            val livreurRef = db.collection("Comptes").document(driverId)
                            val missionRef = db.collection("MissionsLivraison").document()
                            val maintenant = System.currentTimeMillis()
                            val data = hashMapOf<String, Any>(
                                "commandeId" to order.id,
                                "vendeurId" to vendeurId,
                                "vendeurNom" to vendeurNom,
                                "livreurId" to driverId,
                                "livreurNom" to driverName,
                                "livreurTelephone" to driverPhone,
                                "produit" to product,
                                "client" to client,
                                "telephoneClient" to phone,
                                "adresse" to address,
                                "montant" to amount,
                                "paiement" to payment,
                                "statut" to "En attente d'acceptation",
                                "creeLe" to maintenant,
                                "misAJour" to maintenant
                            )

                            db.runTransaction { transaction ->
                                val commandeActuelle = transaction.get(commandeRef)
                                val profilLivreur = transaction.get(livreurRef)
                                if (!commandeActuelle.exists() || !profilLivreur.exists()) {
                                    throw IllegalStateException("Commande ou profil livreur introuvable.")
                                }

                                val statutCommande = commandeActuelle.getString("statut") ?: "Nouvelle"
                                if (statutCommande in listOf(
                                        "Livrée", "Annulée", "Attribuée au livreur",
                                        "En attente d'acceptation du livreur",
                                        "Acceptée par le livreur", "Produits récupérés",
                                        "En cours de livraison"
                                    )
                                ) {
                                    throw IllegalStateException("Cette commande n'est plus disponible.")
                                }

                                val roleLivreur = (
                                    profilLivreur.getString("role")
                                        ?: profilLivreur.getString("type")
                                        ?: ""
                                    ).trim().lowercase(Locale.ROOT)
                                val finAbonnement = profilLivreur.getLong("dateFinAbonnement") ?: 0L
                                val livreurEligible =
                                    roleLivreur == "livreur" &&
                                    profilLivreur.getBoolean("valide") == true &&
                                    profilLivreur.getBoolean("abonnementActif") == true &&
                                    profilLivreur.getBoolean("disponible") == true &&
                                    profilLivreur.getBoolean("enMission") != true &&
                                    finAbonnement > maintenant
                                if (!livreurEligible) {
                                    throw IllegalStateException(
                                        "Ce livreur n'est plus disponible, validé ou abonné."
                                    )
                                }

                                transaction.set(missionRef, data)
                                transaction.update(
                                    commandeRef,
                                    mapOf(
                                        "statut" to "En attente d'acceptation du livreur",
                                        "livreurId" to driverId,
                                        "livreurNom" to driverName,
                                        "livreurTelephone" to driverPhone,
                                        "missionLivraisonId" to missionRef.id,
                                        "misAJour" to maintenant
                                    )
                                )
                                null
                            }
                                .addOnSuccessListener {
                                    toast("Commande envoyée à $driverName. En attente de sa réponse.")
                                    afficherSuiviLivraisonsVendeur(vendeurId)
                                }
                                .addOnFailureListener { e ->
                                    Log.e(
                                        "ATTRIBUTION_LIVREUR",
                                        "Attribution impossible (vendeur=$vendeurId, commande=${order.id}, livreur=$driverId)",
                                        e
                                    )
                                    toast("Attribution refusée par Firestore : ${e.localizedMessage ?: e.javaClass.simpleName}")
                                }
                        }
                        .show()
                })
                root.addView(carte)
            }
        }
        .addOnFailureListener { e ->
            root.removeView(attente)
            root.addView(texte("Erreur : ${e.localizedMessage}", 14f, Color.RED))
        }
}
private fun afficherLivreursAdmin() {
    val adminUid = "1kpZWN50IHhvz4y4OxS60MVjckx1"
    if (FirebaseAuth.getInstance().currentUser?.uid != adminUid) { afficherConnexionAdmin(); return }
    val root = layoutBase()
    root.addView(titre("🚚 LIVREURS INSCRITS"))
    root.addView(bouton("Actualiser") { afficherLivreursAdmin() })
    root.addView(boutonVert("💳 Demandes d'abonnement livreurs") { afficherDemandesAbonnementLivreurAdmin() })
    root.addView(bouton("Administration") { afficherAdministration() })
    val attente = texte("Chargement...", 15f)
    root.addView(attente)
    setContentView(scroll(root))
    db.collection("Comptes").whereEqualTo("role", "livreur").get()
        .addOnSuccessListener { result ->
            root.removeView(attente)
            if (result.isEmpty) root.addView(texte("Aucun livreur inscrit.", 15f))
            result.documents.forEach { doc ->
                val name = doc.getString("nom") ?: "Sans nom"
                val phone = doc.getString("telephone") ?: "Non renseigné"
                val available = doc.getBoolean("disponible") == true
                val valide = doc.getBoolean("valide") == true
                val abonnement = doc.getBoolean("abonnementActif") == true
                val fin = doc.getLong("dateFinAbonnement") ?: 0L
                val abonnementValide = abonnement && fin > System.currentTimeMillis()
                root.addView(texte(
                    "$name\nTéléphone : $phone\nProfil : ${if (valide) "Validé" else "En attente"}\nAbonnement : ${if (abonnementValide) "Actif" else "Inactif / expiré"}\nDisponibilité : ${if (available) "Disponible" else "Indisponible"}",
                    16f, VERT
                ))
                val photoProfil = doc.getString("photoProfilLivreurUrl") ?: ""
                if (photoProfil.isNotBlank()) {
                    val imageProfil = ImageView(this).apply {
                        layoutParams = LinearLayout.LayoutParams(180, 180)
                        scaleType = ImageView.ScaleType.CENTER_CROP
                        contentDescription = "Photo de profil de $name"
                    }
                    root.addView(imageProfil)
                    chargerImageProduit(imageProfil, photoProfil)
                }
            }
        }
        .addOnFailureListener { e -> root.removeView(attente); root.addView(texte("Erreur : ${e.localizedMessage}", 14f)) }
}

// ========================================================
// 2. FINANCES VENDEUR
// ========================================================

private fun afficherFinancesVendeur() {

    val compte = compteActuel()

    if (compte == null) {
        afficherConnexion()
        return
    }

    val uid = FirebaseAuth.getInstance().currentUser?.uid ?: compte.id

    val mesCommandes = commandes.filter {
        it.vendeurId == uid
    }

    val commandesLivrees = mesCommandes.filter {
        it.statut == "Livrée"
    }

    val chiffreAffaires = commandesLivrees.sumOf {
        it.montant.toLongOrNull() ?: 0L
    }

    val nombreCommandes = mesCommandes.size
    val nombreLivrees = commandesLivrees.size

    val root = layoutBase()

    root.addView(titre("💰 Mes finances"))

    root.addView(texte(
        """
        👤 Vendeur : ${compte.nom}

        📦 Total commandes : $nombreCommandes

        ✅ Commandes livrées : $nombreLivrees

        💰 Chiffre d'affaires des commandes livrées : ${formaterNombre(chiffreAffaires.toInt())} FCFA

        📊 Commandes en attente :
        ${mesCommandes.count { it.statut == "Nouvelle" }}

        🚚 En livraison :
        ${mesCommandes.count { it.statut == "En livraison" }}

        ❌ Commandes annulées :
        ${mesCommandes.count { it.statut == "Annulée" }}
        """.trimIndent(),
        17f,
        VERT
    ).apply {
        setBackgroundColor(Color.WHITE)
        setPadding(20, 25, 20, 25)
    })

    root.addView(texte(
        "Le chiffre d'affaires affiché correspond uniquement aux commandes marquées Livrée. Les commissions ne sont pas encore déduites.",
        14f,
        Color.GRAY
    ))

    root.addView(bouton("🔄 Actualiser") {
        afficherFinancesVendeur()
    })

    root.addView(bouton("⬅️ Retour") {
        afficherEspaceVendeur()
    })

    setContentView(scroll(root))
}


// ========================================================
// 3. NOTIFICATIONS VENDEUR
// ========================================================

private fun afficherNotificationsVendeur() {

    val compte = compteActuel()

    if (compte == null) {
        afficherConnexion()
        return
    }

    val uid = FirebaseAuth.getInstance().currentUser?.uid

    if (uid.isNullOrBlank()) {
        afficherConnexion()
        return
    }

    val root = layoutBase()

    root.addView(titre("🔔 Mes notifications"))

    root.addView(texte(
        "👤 ${compte.nom}",
        17f,
        VERT
    ))

    root.addView(texte(
        """
        📦 Commandes : ${commandes.count {
            it.vendeurId == uid && it.statut == "Nouvelle"
        }} nouvelle(s) commande(s).

        🚚 Livraisons : ${commandes.count {
            it.vendeurId == uid && it.statut == "En livraison"
        }} livraison(s) en cours.

        💎 Abonnement : ${
            if (compte.abonnementActif) "Actif" else "Non actif"
        }
        """.trimIndent(),
        16f
    ))

    root.addView(texte(
        "Les notifications détaillées nécessitent le raccordement à la collection de notifications de ton projet Firebase.",
        14f,
        Color.GRAY
    ))

    root.addView(boutonVert("🔄 Actualiser") {
        afficherNotificationsVendeur()
    })

    root.addView(bouton("⬅️ Retour") {
        afficherEspaceVendeur()
    })

    setContentView(scroll(root))
}


// ========================================================
// 4. PROFIL VENDEUR
// ========================================================

private fun afficherProfilVendeur() {

    val compte = compteActuel()

    if (compte == null) {
        afficherConnexion()
        return
    }

    val root = layoutBase()

    root.addView(titre("⚙️ Mon profil vendeur"))

    root.addView(texte(
        """
        👤 Nom : ${compte.nom}

        🏢 Entreprise : ${compte.entreprise}

        📧 Email : ${compte.email}

        📞 Téléphone : ${compte.telephone}

        📍 Adresse : ${compte.adresse}

        💎 Abonnement : ${
            if (compte.abonnementActif) "Actif" else "Inactif"
        }
        """.trimIndent(),
        17f,
        VERT
    ).apply {
        setBackgroundColor(Color.WHITE)
        setPadding(20, 20, 20, 20)
    })

    root.addView(boutonVert("✏️ Modifier mes informations") {

        val formulaire = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 10, 20, 10)
        }

        val nom = android.widget.EditText(this).apply {
            hint = "Nom"
            setText(compte.nom)
        }

        val entreprise = android.widget.EditText(this).apply {
            hint = "Entreprise"
            setText(compte.entreprise)
        }

        val email = android.widget.EditText(this).apply {
            hint = "Email"
            setText(compte.email)
        }

        val telephone = android.widget.EditText(this).apply {
            hint = "Téléphone"
            setText(compte.telephone)
        }

        val adresse = android.widget.EditText(this).apply {
            hint = "Adresse"
            setText(compte.adresse)
        }

        formulaire.addView(nom)
        formulaire.addView(entreprise)
        formulaire.addView(email)
        formulaire.addView(telephone)
        formulaire.addView(adresse)

        android.app.AlertDialog.Builder(this)
            .setTitle("Modifier mon profil")
            .setView(formulaire)
            .setNegativeButton("Annuler", null)
            .setPositiveButton("Enregistrer") { _, _ ->

                val nouveauNom = nom.text.toString().trim()
                val nouvelleEntreprise = entreprise.text.toString().trim()
                val nouvelEmail = email.text.toString().trim()
                val nouveauTelephone = telephone.text.toString().trim()
                val nouvelleAdresse = adresse.text.toString().trim()

                if (nouveauNom.isEmpty() || nouvelEmail.isEmpty()) {
                    toast("Le nom et l'email sont obligatoires")
                    return@setPositiveButton
                }

                val donnees = hashMapOf<String, Any>(
                    "nom" to nouveauNom,
                    "entreprise" to nouvelleEntreprise,
                    "email" to nouvelEmail,
                    "telephone" to nouveauTelephone,
                    "adresse" to nouvelleAdresse
                )

                FirebaseFirestore.getInstance()
                    .collection("Comptes")
                    .document(compte.id)
                    .update(donnees as Map<String, Any>)
                    .addOnSuccessListener {

                        compte.nom = nouveauNom
                        compte.entreprise = nouvelleEntreprise
                        compte.email = nouvelEmail
                        compte.telephone = nouveauTelephone
                        compte.adresse = nouvelleAdresse

                        toast("Profil mis à jour")

                        afficherEnRemplacantEcran { afficherProfilVendeur() }
                    }
                    .addOnFailureListener { erreur ->
                        toast("Erreur : ${erreur.localizedMessage}")
                    }
            }
            .show()
    })

    root.addView(bouton("⬅️ Retour") {
        afficherEspaceVendeur()
    })

    setContentView(scroll(root))
}

// ========================================================  
// TABLEAU DE BORD  
// ========================================================  

private fun afficherTableauDeBord() {  

    val root =  
        layoutBase()  

    root.addView(  
        titre(  
            "📊 Tableau de bord"  
        )  
    )  

    var montant = 0  

    for (commande in commandes) {  

        if (  
            commande.statut !=  
            "Annulée"  
        ) {  

            montant +=  
                commande.montant  
                    .toIntOrNull()  
                    ?: 0  
        }  
    }  

    root.addView(  
        texte(  
            """  
            🛍️ Produits : ${produits.size}  
              
            📦 Commandes : ${commandes.size}  
              
            👥 Comptes : ${comptes.size}  
              
            💰 Chiffre d'affaires :  
            ${formaterNombre(montant)} FCFA  
            """.trimIndent(),  
            19f,  
            VERT  
        ).apply {  

            gravity =  
                Gravity.CENTER  

            typeface =  
                Typeface.DEFAULT_BOLD  

            setBackgroundColor(  
                Color.WHITE  
            )  
        }  
    )  

    setContentView(  
        scroll(root)  
    )  
}  

// ========================================================  
// STOCK  
// ========================================================  

private fun afficherStock() {  

    val root =  
        layoutBase()  

    root.addView(  
        titre(  
            "📦 Gestion du stock"  
        )  
    )  

    for (produit in produits) {  

        val bloc =  
            LinearLayout(this).apply {  

                orientation =  
                    LinearLayout.VERTICAL  

                setPadding(  
                    12,  
                    12,  
                    12,  
                    12  
                )  

                setBackgroundColor(  
                    Color.WHITE  
                )  
            }  

        bloc.addView(  
            texte(  
                produit.nom,  
                18f,  
                VERT  
            ).apply {  

                typeface =  
                    Typeface.DEFAULT_BOLD  
            }  
        )  

        bloc.addView(  
            texte(  
                "Stock : ${produit.stock}",  
                16f,  
                if (produit.stock <= 5) {  
                    Color.RED  
                } else {  
                    VERT  
                }  
            )  
        )  

        bloc.addView(  
            bouton(  
                "➕ Ajouter du stock"  
            ) {  

                val champ =  
                    EditText(this).apply {  

                        hint =  
                            "Quantité"  

                        inputType =  
                            InputType.TYPE_CLASS_NUMBER  
                    }  

                AlertDialog.Builder(this)  
                    .setTitle(  
                        "Ajouter du stock"  
                    )  
                    .setView(  
                        champ  
                    )  
                    .setNegativeButton(  
                        "Annuler",  
                        null  
                    )  
                    .setPositiveButton(  
                        "Ajouter"  
                    ) { _, _ ->  

                        val q =  
                            champ.text  
                                .toString()  
                                .toIntOrNull()  
                                ?: 0  

                        if (q <= 0) {  

                            toast(  
                                "Quantité invalide"  
                            )  

                            return@setPositiveButton  
                        }  

                        val nouveauStock = produit.stock + q
                        toast("Mise à jour du stock...")
                        db.collection("Produits").document(produit.id)
                            .update(
                                mapOf(
                                    "stock" to nouveauStock,
                                    "actif" to (nouveauStock > 0),
                                    "disponible" to (nouveauStock > 0)
                                )
                            )
                            .addOnSuccessListener {
                                produit.stock = nouveauStock
                                produit.actif = nouveauStock > 0
                                sauvegarderProduitsLocalement()
                                toast("Stock enregistré")
                                afficherEnRemplacantEcran { afficherStock() }
                            }
                            .addOnFailureListener { erreur ->
                                toast("Stock non enregistré : " + erreur.localizedMessage)
                            }
                    }  
                    .show()  
            }  
        )  

        root.addView(  
            bloc  
        )  
    }  

    setContentView(  
        scroll(root)  
    )  
}  

// ========================================================
// VIE ESPOIR MARKETING
// CONNEXION ADMINISTRATEUR AVEC FIREBASE
// ========================================================

private fun afficherConnexionAdmin() {

    // ====================================================
    // 1. IDENTIFIANT OFFICIEL DE L'ADMINISTRATEUR
    // ====================================================

    val uidAdministrateur =
        "1kpZWN50IHhvz4y4OxS60MVjckx1"

    // ====================================================
    // 2. RÉCUPÉRER LE COMPTE FIREBASE CONNECTÉ
    // ====================================================

    val utilisateur =
        com.google.firebase.auth.FirebaseAuth
            .getInstance()
            .currentUser

    // ====================================================
    // 3. SI AUCUN COMPTE N'EST CONNECTÉ
    // ====================================================

    if (utilisateur == null) {

        adminConnecte = false

        AlertDialog.Builder(this)
            .setTitle("🔐 Connexion nécessaire")
            .setMessage(
                "Veuillez d'abord vous connecter à votre " +
                "compte Firebase pour accéder à l'administration."
            )
            .setPositiveButton("Se connecter") { _, _ ->

                afficherConnexion()
            }
            .setNegativeButton("Annuler", null)
            .show()

        return
    }

    // ====================================================
    // 4. VÉRIFIER L'IDENTIFIANT ADMINISTRATEUR
    // ====================================================

    if (utilisateur.uid == uidAdministrateur) {

        // Compte administrateur reconnu
        adminConnecte = true

        toast(
            "Bienvenue dans l'administration VIE ESPOIR MARKETING"
        )

        // Ouvrir le tableau de bord administrateur
        afficherAdministration()

    } else {

        // Compte non autorisé
        adminConnecte = false

        AlertDialog.Builder(this)
            .setTitle("⛔ Accès administrateur refusé")
            .setMessage(
                "Ce compte Firebase n'est pas autorisé " +
                "à accéder à l'administration."
            )
            .setPositiveButton("OK", null)
            .show()
    }
}

// ========================================================
// FIN DE LA CONNEXION ADMINISTRATEUR
// ========================================================

    
private fun afficherAdministration() {

    val uidAdministrateur = "1kpZWN50IHhvz4y4OxS60MVjckx1"

    val utilisateur = FirebaseAuth.getInstance().currentUser

    if (utilisateur == null || utilisateur.uid != uidAdministrateur) {
        adminConnecte = false
        afficherConnexionAdmin()
        return
    }

    adminConnecte = true

    // =========================================
    // COULEURS
    // =========================================

    val vert = android.graphics.Color.rgb(23, 107, 58)
    val fond = android.graphics.Color.rgb(243, 248, 245)
    val gris = android.graphics.Color.rgb(100, 116, 139)
    val blanc = android.graphics.Color.WHITE

    fun dp(v: Int): Int =
        (v * resources.displayMetrics.density).toInt()

    // =========================================
    // CONTENEUR PRINCIPAL
    // =========================================

    val root = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(16), dp(16), dp(16), dp(22))
        setBackgroundColor(fond)
        clipToPadding = false
    }

    // =========================================
    // EN-TÊTE ADMINISTRATEUR
    // =========================================

    val entete = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(20), dp(24), dp(20), dp(24))

        background = android.graphics.drawable.GradientDrawable().apply {
            setColor(vert)
            cornerRadius = dp(22).toFloat()
        }
    }

    entete.addView(
        TextView(this).apply {
            text = "👑 VIE ESPOIR MARKETING"
            textSize = 19f
            setTextColor(blanc)
            setTypeface(null, android.graphics.Typeface.BOLD)
        }
    )

    entete.addView(
        TextView(this).apply {
            text = "TABLEAU DE BORD ADMINISTRATEUR"
            textSize = 14f
            setTextColor(blanc)
            setPadding(0, dp(14), 0, dp(7))
        }
    )

    entete.addView(
        TextView(this).apply {
            text = "Bienvenue dans votre espace de gestion."
            textSize = 15f
            setTextColor(blanc)
        }
    )

    root.addView(
        entete,
        LinearLayout.LayoutParams(-1, -2).apply {
            bottomMargin = dp(24)
        }
    )

    // =========================================
    // TITRE DES RUBRIQUES
    // =========================================

    root.addView(
        TextView(this).apply {
            text = "GESTION DE VOTRE ENTREPRISE"
            textSize = 16f
            setTextColor(vert)
            setTypeface(null, android.graphics.Typeface.BOLD)
            setPadding(0, 0, 0, dp(18))
        }
    )

    // =========================================
    // FONCTION DE VÉRIFICATION ADMIN
    // =========================================

    fun verifierAdministrateur(): Boolean {

        val admin = FirebaseAuth.getInstance().currentUser

        if (admin == null || admin.uid != uidAdministrateur) {
            adminConnecte = false
            afficherConnexionAdmin()
            return false
        }

        adminConnecte = true
        return true
    }

    // =========================================
    // MESSAGE POUR LES RUBRIQUES À CONNECTER
    // =========================================

    fun afficherInformation(
        titre: String,
        message: String
    ) {
        if (!verifierAdministrateur()) return

        AlertDialog.Builder(this)
            .setTitle(titre)
            .setMessage(message)
            .setPositiveButton("FERMER", null)
            .show()
    }

    // =========================================
    // CRÉATION DES CARTES
    // =========================================

    fun creerCarte(
        icone: String,
        nom: String,
        description: String,
        couleur: Int,
        action: () -> Unit
    ): LinearLayout {

        return LinearLayout(this).apply {

            orientation = LinearLayout.VERTICAL
            gravity = android.view.Gravity.CENTER_VERTICAL

            setPadding(
                dp(15),
                dp(17),
                dp(10),
                dp(17)
            )

            background =
                android.graphics.drawable.GradientDrawable().apply {

                    setColor(blanc)
                    cornerRadius = dp(19).toFloat()

                    setStroke(
                        dp(1),
                        android.graphics.Color.rgb(230, 235, 231)
                    )
                }

            elevation = dp(3).toFloat()

            isClickable = true
            isFocusable = true

            // ICÔNE

            addView(
                TextView(this@MainActivity).apply {
                    text = icone
                    textSize = 31f
                    setPadding(0, 0, 0, dp(13))
                }
            )

            // NOM DE LA RUBRIQUE

            addView(
                TextView(this@MainActivity).apply {
                    text = nom
                    textSize = 17f
                    setTextColor(couleur)
                    setTypeface(
                        null,
                        android.graphics.Typeface.BOLD
                    )
                }
            )

            // DESCRIPTION

            addView(
                TextView(this@MainActivity).apply {
                    text = description
                    textSize = 13f
                    setTextColor(gris)
                    setPadding(0, dp(7), 0, 0)
                }
            )

            // ACTION

            setOnClickListener {

                if (!verifierAdministrateur()) {
                    return@setOnClickListener
                }

                action()
            }
        }
    }

    // =========================================
    // DISPOSITION DEUX COLONNES
    // =========================================

    fun ajouterLigne(
        gauche: View,
        droite: View
    ) {

        val ligne = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            weightSum = 2f
        }

        ligne.addView(
            gauche,
            LinearLayout.LayoutParams(
                0,
                dp(145),
                1f
            ).apply {
                marginEnd = dp(7)
                bottomMargin = dp(14)
            }
        )

        ligne.addView(
            droite,
            LinearLayout.LayoutParams(
                0,
                dp(145),
                1f
            ).apply {
                marginStart = dp(7)
                bottomMargin = dp(14)
            }
        )

        root.addView(ligne)
    }

    // =========================================
    // 1. VENDEURS
    // =========================================

    val vendeurs = creerCarte(
        "👥",
        "Vendeurs",
        "Gestion des comptes",
        android.graphics.Color.rgb(23, 107, 58)
    ) {
        afficherVendeursAdmin()
    }

    // =========================================
    // 2. ABONNEMENTS
    // =========================================

   
val abonnements = creerCarte(
    "💳",
    "Abonnements",
    "Paiements et activation",
    android.graphics.Color.rgb(37, 99, 235)
) {
    afficherDemandesAbonnementAdmin()
}


    // =========================================
    // 3. PRODUITS
    // =========================================

    val produits = creerCarte(
        "📦",
        "Produits",
        "Ajouter et gérer",
        android.graphics.Color.rgb(217, 119, 6)
    ) {
        afficherAjouterProduit()
    }

    // =========================================
    // 4. COMMANDES
    // =========================================

    val commandes = creerCarte(
        "🛒",
        "Commandes",
        "Suivi des ventes",
        android.graphics.Color.rgb(124, 58, 237)
    ) {
        afficherCommandesAdmin()
    }

    // =========================================
    // 5. NOTIFICATIONS
    // =========================================

    val notifications = creerCarte(
        "🔔",
        "Notifications",
        "Alertes et messages",
        android.graphics.Color.rgb(219, 39, 119)
    ) {
        afficherEvenementsAdmin()
    }

    // =========================================
    // 6. FINANCES
    // =========================================

    val finances = creerCarte(
        "📊",
        "Gestion finances",
        "Ventes et revenus",
        android.graphics.Color.rgb(8, 145, 178)
    ) {
        afficherFinancesAdmin()
    }

    val livreurs = creerCarte(
        "🚚",
        "Livreurs",
        "Comptes, abonnements et tarifs",
        android.graphics.Color.rgb(5, 150, 105)
    ) {
        afficherLivreursAdmin()
    }

    // =========================================
    // AFFICHAGE DES SIX CARTES
    // =========================================

    ajouterLigne(vendeurs, abonnements)

    ajouterLigne(produits, commandes)

    ajouterLigne(notifications, finances)

    val missions = creerCarte(
        "📋",
        "Missions",
        "Suivi des livraisons",
        android.graphics.Color.rgb(5, 120, 100)
    ) {
        afficherLivreursAdmin()
    }
    ajouterLigne(livreurs, missions)

    val statistiques = creerCarte(
        "📈",
        "Statistiques",
        "Visiteurs, vendeurs et activité",
        android.graphics.Color.rgb(14, 116, 144)
    ) {
        afficherStatistiquesAdmin()
    }
    root.addView(
        statistiques,
        LinearLayout.LayoutParams(-1, dp(145)).apply {
            bottomMargin = dp(14)
        }
    )

    // =========================================
    // 7. PARAMÈTRES ADMINISTRATEUR
    // =========================================

    val parametres = bouton(
        "⚙️ PARAMÈTRES ADMINISTRATEUR"
    ) {

        afficherInformation(
            "PARAMÈTRES ADMINISTRATEUR",
            "Cette rubrique permettra de configurer les informations de l'entreprise, les paramètres de gestion et les accès administrateur."
        )
    }

    root.addView(
        parametres,
        LinearLayout.LayoutParams(-1, dp(58)).apply {
            bottomMargin = dp(14)
        }
    )

    // =========================================
    // 8. QUITTER L'ADMINISTRATION
    // =========================================

    val quitter = bouton(
        "🚪 QUITTER L'ADMINISTRATION"
    ) {

        if (!verifierAdministrateur()) {
            return@bouton
        }

        AlertDialog.Builder(this)
            .setTitle("Quitter l'administration")
            .setMessage(
                "Voulez-vous vraiment quitter votre espace administrateur ?"
            )
            .setNegativeButton("ANNULER", null)
            .setPositiveButton("QUITTER") { _, _ ->

                adminConnecte = false
                afficherAccueil()
            }
            .show()
    }

    root.addView(
        quitter,
        LinearLayout.LayoutParams(-1, dp(58))
    )

    // =========================================
    // AFFICHAGE FINAL
    // =========================================

    val page = scroll(root)

    viderHistoriqueEtAfficher(page)
    marquerPagePrincipaleEspace("ADMIN")
}


private fun afficherStatistiquesAdmin() {
    val uidAdmin = "1kpZWN50IHhvz4y4OxS60MVjckx1"
    val utilisateur = FirebaseAuth.getInstance().currentUser
    if (utilisateur == null || utilisateur.uid != uidAdmin) {
        afficherConnexionAdmin()
        return
    }

    val root = layoutBase()
    root.addView(titre("📈 STATISTIQUES DE LA BOUTIQUE"))
    root.addView(texte(
        "Suivi des visites du site web, des vendeurs, des produits consultés et des commandes.",
        15f,
        TEXTE
    ))
    root.addView(bouton("⬅ RETOUR À L'ADMINISTRATION") {
        afficherAdministration()
    })

    val chargement = texte("Chargement des statistiques...", 15f)
    root.addView(chargement)
    val zoneResultats = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
    }
    root.addView(zoneResultats)
    viderHistoriqueEtAfficher(scroll(root))

    val maintenant = System.currentTimeMillis()
    val debutJour = java.util.Calendar.getInstance().apply {
        set(java.util.Calendar.HOUR_OF_DAY, 0)
        set(java.util.Calendar.MINUTE, 0)
        set(java.util.Calendar.SECOND, 0)
        set(java.util.Calendar.MILLISECOND, 0)
    }.timeInMillis
    val debutSemaine = maintenant - 7L * 24L * 60L * 60L * 1000L
    val debutMois = maintenant - 30L * 24L * 60L * 60L * 1000L

    var visitesAujourdHui = 0
    var visitesSemaine = 0
    var visitesMois = 0
    var visiteursUniquesMois = 0
    var consultationsProduitsMois = 0
    var nombreVendeurs = 0
    var vendeursActifs = 0
    var nombreCommandes = 0
    val erreurs = mutableListOf<String>()
    var reponses = 0

    fun afficherSiTermine() {
        reponses++
        if (reponses < 3) return

        chargement.text = ""
        zoneResultats.removeAllViews()

        fun ligneStatistique(libelle: String, valeur: String) {
            val carte = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(18, 15, 18, 15)
                background = android.graphics.drawable.GradientDrawable().apply {
                    setColor(Color.WHITE)
                    cornerRadius = 16f
                    setStroke(1, Color.rgb(225, 235, 228))
                }
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { setMargins(0, 6, 0, 6) }
            }
            carte.addView(texte(valeur, 23f, VERT))
            carte.addView(texte(libelle, 14f, TEXTE))
            zoneResultats.addView(carte)
        }

        zoneResultats.addView(texte("🌐 VISITES DU SITE WEB", 17f, VERT))
        ligneStatistique("Visites aujourd'hui", visitesAujourdHui.toString())
        ligneStatistique("Visites sur les 7 derniers jours", visitesSemaine.toString())
        ligneStatistique("Visites sur les 30 derniers jours", visitesMois.toString())
        ligneStatistique("Visiteurs distincts sur les 30 derniers jours", visiteursUniquesMois.toString())

        zoneResultats.addView(texte("🛍️ ACTIVITÉ DE LA BOUTIQUE", 17f, VERT))
        ligneStatistique("Vendeurs inscrits", nombreVendeurs.toString())
        ligneStatistique("Vendeurs validés / actifs", vendeursActifs.toString())
        ligneStatistique("Produits consultés sur les 30 derniers jours", consultationsProduitsMois.toString())
        ligneStatistique("Commandes enregistrées", nombreCommandes.toString())

        if (erreurs.isNotEmpty()) {
            zoneResultats.addView(texte(
                "Certaines données n'ont pas pu être chargées : " + erreurs.joinToString(" ; "),
                13f
            ))
        }
        zoneResultats.addView(texte(
            "Les visites sont comptabilisées à partir de l'installation du suivi sur le site. Les anciennes visites ne peuvent pas être reconstituées.",
            13f
        ))
    }

    FirebaseFirestore.getInstance().collection("StatistiquesVisites").get()
        .addOnSuccessListener { resultat ->
            val visiteurs = mutableSetOf<String>()
            for (doc in resultat.documents) {
                val type = (doc.getString("type") ?: "page_view").lowercase(Locale.ROOT)
                val date = when (val valeur = doc.get("createdAt")) {
                    is com.google.firebase.Timestamp -> valeur.toDate().time
                    is Number -> valeur.toLong()
                    else -> 0L
                }
                if (type == "page_view" && date > 0L) {
                    if (date >= debutJour) visitesAujourdHui++
                    if (date >= debutSemaine) visitesSemaine++
                    if (date >= debutMois) {
                        visitesMois++
                        doc.getString("visitorId")?.takeIf { it.isNotBlank() }?.let { visiteurs.add(it) }
                    }
                } else if (type == "product_view" && date >= debutMois) {
                    consultationsProduitsMois++
                }
            }
            visiteursUniquesMois = visiteurs.size
            afficherSiTermine()
        }
        .addOnFailureListener { erreur ->
            erreurs.add("visites (" + (erreur.localizedMessage ?: "accès refusé") + ")")
            afficherSiTermine()
        }

    FirebaseFirestore.getInstance().collection("Comptes").get()
        .addOnSuccessListener { resultat ->
            val vendeurs = resultat.documents.filter { doc ->
                (doc.getString("role") ?: doc.getString("type") ?: "")
                    .trim().equals("vendeur", ignoreCase = true)
            }
            nombreVendeurs = vendeurs.size
            vendeursActifs = vendeurs.count { it.getBoolean("valide") == true }
            afficherSiTermine()
        }
        .addOnFailureListener { erreur ->
            erreurs.add("vendeurs (" + (erreur.localizedMessage ?: "accès refusé") + ")")
            afficherSiTermine()
        }

    FirebaseFirestore.getInstance().collection("Commandes").get()
        .addOnSuccessListener { resultat ->
            nombreCommandes = resultat.size()
            afficherSiTermine()
        }
        .addOnFailureListener { erreur ->
            erreurs.add("commandes (" + (erreur.localizedMessage ?: "accès refusé") + ")")
            afficherSiTermine()
        }
}

private fun afficherFinancesAdmin() {
    val uidAdmin = "1kpZWN50IHhvz4y4OxS60MVjckx1"
    val utilisateur = FirebaseAuth.getInstance().currentUser
    if (utilisateur == null || utilisateur.uid != uidAdmin) {
        afficherConnexionAdmin()
        return
    }

    val root = layoutBase()
    root.addView(titre("📊 GESTION DES FINANCES"))
    root.addView(texte("Bilan des commandes et des abonnements enregistrés.", 15f, TEXTE))
    root.addView(bouton("⬅ RETOUR À L'ADMINISTRATION") { afficherAdministration() })
    val chargement = texte("Chargement des données financières...", 15f)
    root.addView(chargement)
    viderHistoriqueEtAfficher(scroll(root))

    val db = FirebaseFirestore.getInstance()
    db.collection("Commandes").get()
        .addOnSuccessListener { commandesResultat ->
            val nombreCommandes = commandesResultat.size()
            var chiffreAffaires = 0L
            var commandesLivrees = 0
            var commandesEnAttente = 0

            for (doc in commandesResultat.documents) {
                val montant = (doc.get("montant") as? Number)?.toLong()
                    ?: doc.getString("montant")
                        ?.replace(" ", "")?.replace(",", ".")
                        ?.toDoubleOrNull()?.toLong() ?: 0L
                chiffreAffaires += montant
                val statut = (doc.getString("statut") ?: "").lowercase()
                if (statut.contains("livr")) commandesLivrees++
                if (statut.contains("nouvelle") || statut.contains("attente")) commandesEnAttente++
            }

            root.removeView(chargement)
            root.addView(texte("COMMANDES : $nombreCommandes", 18f, VERT))
            root.addView(texte("CHIFFRE D'AFFAIRES DES COMMANDES : ${formaterNombre(chiffreAffaires.toInt())} FCFA", 17f, TEXTE))
            root.addView(texte("Commandes livrées : $commandesLivrees", 15f, TEXTE))
            root.addView(texte("Commandes en attente : $commandesEnAttente", 15f, TEXTE))
            root.addView(texte("Remarque : le chiffre d'affaires additionne les montants des commandes enregistrées, quel que soit leur statut.", 13f, TEXTE))
            db.collection("PaiementsAbonnement")
                .whereEqualTo("statut", "valide")
                .get()
                .addOnSuccessListener { paiements ->
                    var totalAbonnements = 0L
                    for (doc in paiements.documents) {
                        totalAbonnements += (doc.get("montant") as? Number)?.toLong()
                            ?: doc.getString("montant")?.toLongOrNull() ?: 0L
                    }
                    root.addView(texte("ABONNEMENTS VALIDÉS : ${paiements.size()}", 17f, VERT))
                    root.addView(texte("Total abonnements validés : ${formaterNombre(totalAbonnements.toInt())} FCFA", 16f, TEXTE))
                }
                .addOnFailureListener { erreur ->
                    root.addView(texte("Données d'abonnement indisponibles : ${erreur.localizedMessage}", 13f, TEXTE))
                }
        }
        .addOnFailureListener { erreur ->
            root.removeView(chargement)
            root.addView(texte("Impossible de charger les finances : ${erreur.localizedMessage}", 15f, Color.RED))
            root.addView(boutonVert("🔄 RÉESSAYER") { afficherFinancesAdmin() })
        }
}

// ========================================================
// FIN TABLEAU DE BORD ADMINISTRATEUR
// ========================================================

private fun afficherDemandesAbonnementAdmin() {

    // =========================================
    // IDENTIFICATION ADMINISTRATEUR
    // =========================================

    val uidAdmin = "1kpZWN50IHhvz4y4OxS60MVjckx1"

    val utilisateur = FirebaseAuth.getInstance().currentUser

    if (utilisateur == null || utilisateur.uid != uidAdmin) {
        afficherConnexionAdmin()
        return
    }

    val db = com.google.firebase.firestore.FirebaseFirestore
        .getInstance()

    val root = layoutBase()

    // =========================================
    // TITRE
    // =========================================

    root.addView(
        titre("💳 Demandes d'abonnement")
    )

    // =========================================
    // ACTUALISER
    // =========================================

    root.addView(
        bouton("🔄 ACTUALISER") {
            afficherDemandesAbonnementAdmin()
        }
    )

    // =========================================
    // RETOUR
    // =========================================

    root.addView(
        bouton("⬅️ RETOUR") {
            afficherAdministration()
        }
    )

    // =========================================
    // CHARGEMENT
    // =========================================

    val chargement = texte(
        "⏳ Chargement des demandes...",
        16f
    )

    root.addView(chargement)

    setContentView(scroll(root))

    android.util.Log.d(
        "ADMIN_ABONNEMENT",
        "Chargement des demandes démarré"
    )

    // =========================================
    // LECTURE FIREBASE
    // =========================================

    // Afficher toutes les demandes : en attente, validées et refusées.
    // L'administrateur garde ainsi l'historique complet des abonnements.
    db.collection("PaiementsAbonnement")
        .get()
        .addOnSuccessListener { resultat ->

            root.removeView(chargement)

            android.util.Log.d(
                "ADMIN_ABONNEMENT",
                "Demandes trouvées : ${resultat.size()}"
            )

            if (resultat.isEmpty) {
                root.addView(texte("📭 Aucune demande d'abonnement enregistrée.", 17f))
                return@addOnSuccessListener
            }

            val demandesTriees = resultat.documents.sortedByDescending { document ->
                val date = document.get("dateDemande")
                when (date) {
                    is com.google.firebase.Timestamp -> date.toDate().time
                    is Number -> date.toLong()
                    else -> 0L
                }
            }

            // =================================
            // AFFICHAGE DES DEMANDES
            // =================================

            for (document in demandesTriees) {

                // Les demandes livreur ont leur propre écran et leur propre validation.
                if (document.getString("typeCompte") == "livreur") continue

                val nom = document.getString("nomVendeur")
                    ?: "Inconnu"

                val vendeurId = document.getString("vendeurId")
                    ?: ""

                val mois = (
                    document.get("formuleMois") as? Number
                )?.toLong()
                    ?: document.getString("formuleMois")?.toLongOrNull()
                    ?: 0L

                val montant = (
                    document.get("montant") as? Number
                )?.toLong()
                    ?: document.getString("montant")?.toLongOrNull()
                    ?: 0L

                val telephone = document.getString("telephone")
                    ?: "Non renseigné"

                val moyen = document.getString("moyenPaiement")
                    ?: "Non renseigné"
                val statutDemande = document.getString("statut") ?: "inconnu"
                val statutAffiche = when (statutDemande) {
                    "en_attente" -> "EN ATTENTE DE VALIDATION"
                    "valide" -> "ABONNEMENT ACCEPTÉ / ACTIVÉ"
                    "refuse" -> "DEMANDE REFUSÉE"
                    else -> statutDemande.uppercase(Locale.ROOT)
                }

                // CARTE DEMANDE

                val carte = android.widget.LinearLayout(this).apply {

                    orientation =
                        android.widget.LinearLayout.VERTICAL

                    setPadding(25, 25, 25, 25)

                    setBackgroundColor(
                        android.graphics.Color.rgb(240, 245, 240)
                    )

                    val params =
                        android.widget.LinearLayout.LayoutParams(
                            android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                            android.widget.LinearLayout.LayoutParams.WRAP_CONTENT
                        )

                    params.setMargins(10, 15, 10, 15)

                    layoutParams = params
                }

                carte.addView(
                    texte("👤 VENDEUR : $nom", 18f)
                )

                carte.addView(
                    texte("📞 Téléphone : $telephone", 15f)
                )

                carte.addView(
                    texte("🆔 Identifiant : $vendeurId", 13f)
                )

                carte.addView(
                    texte("📅 Durée : $mois mois", 16f)
                )

                carte.addView(
                    texte("💰 Montant : $montant FCFA", 17f)
                )

                carte.addView(
                    texte("💳 Paiement : $moyen", 15f)
                )

                carte.addView(
                    texte("📌 STATUT : $statutAffiche", 16f,
                        if (statutDemande == "valide") VERT
                        else if (statutDemande == "refuse") Color.RED
                        else TEXTE)
                )

                // Les décisions ne sont possibles que pour une demande en attente.
                if (statutDemande == "en_attente") {
                    carte.addView(
                        boutonVert("✅ ACCEPTER ET ACTIVER") {
                            if (vendeurId.isBlank()) {
                                toast("Identifiant vendeur introuvable")
                                return@boutonVert
                            }
                            if (mois !in 1L..3L) {
                                toast("Durée d'abonnement invalide")
                                return@boutonVert
                            }
                            activerAbonnementVendeur(
                                document.id,
                                vendeurId,
                                mois.toInt()
                            )
                        }
                    )

                    carte.addView(
                        bouton("❌ REFUSER LA DEMANDE") {
                            AlertDialog.Builder(this)
                                .setTitle("Refuser cet abonnement ?")
                                .setMessage("La demande de $nom sera marquée comme refusée.")
                                .setNegativeButton("Annuler", null)
                                .setPositiveButton("Confirmer") { _, _ ->
                                    db.collection("PaiementsAbonnement")
                                        .document(document.id)
                                        .update(
                                            mapOf(
                                                "statut" to "refuse",
                                                "dateRefus" to com.google.firebase.firestore.FieldValue.serverTimestamp()
                                            )
                                        )
                                        .addOnSuccessListener {
                                            toast("Demande refusée")
                                            afficherDemandesAbonnementAdmin()
                                        }
                                        .addOnFailureListener { erreur ->
                                            toast("Erreur de refus : ${erreur.localizedMessage}")
                                        }
                                }
                                .show()
                        }
                    )
                }

                root.addView(carte)
            }
        }

        // =====================================
        // ERREUR FIREBASE
        // =====================================

        .addOnFailureListener { erreur ->

            root.removeView(chargement)

            android.util.Log.e(
                "ADMIN_ABONNEMENT",
                "ÉCHEC DU CHARGEMENT FIREBASE",
                erreur
            )

            root.addView(
                texte(
                    "❌ Impossible de charger les demandes.",
                    17f
                )
            )

            root.addView(
                texte(
                    "Détail Firebase : ${erreur.message}",
                    14f
                )
            )

            toast(
                "Erreur Firebase : ${erreur.message}"
            )
        }
}


// ========================================================
// VIE ESPOIR MARKETING
// ADMINISTRATION - GESTION DES VENDEURS FIREBASE
// BOUTONS VALIDER ET REFUSER
// ========================================================

private fun afficherVendeursAdmin() {

    if (!adminConnecte) {
        afficherConnexionAdmin()
        return
    }

    val root = layoutBase()

    root.addView(titre("👥 Gestion des vendeurs"))
    root.addView(
        texte("Chargement des vendeurs Firebase...", 16f, VERT)
    )

    root.addView(
        bouton("⬅ Retour administration") {
            afficherAdministration()
        }
    )

    setContentView(scroll(root))

    // ====================================================
    // CHARGEMENT DES VENDEURS FIREBASE
    // ====================================================

    db.collection("Comptes")
        .whereEqualTo("role", "vendeur")
        .get()
        .addOnSuccessListener { resultat ->

            if (isFinishing || isDestroyed) return@addOnSuccessListener

            val page = layoutBase()

            page.addView(titre("👥 Vendeurs enregistrés"))

            page.addView(
                texte(
                    "Nombre de vendeurs : ${resultat.size()}",
                    17f,
                    VERT
                )
            )

            if (resultat.isEmpty) {
                page.addView(
                    texte("Aucun vendeur enregistré.", 16f)
                )
            }

            // ============================================
            // AFFICHAGE DE CHAQUE VENDEUR
            // ============================================

            for (document in resultat.documents) {

                val uid = document.id

                val nom = document.getString("nom") ?: ""
                val entreprise = document.getString("entreprise") ?: ""
                val email = document.getString("email") ?: ""
                val telephone = document.getString("telephone") ?: ""
                val adresse = document.getString("adresse") ?: ""

                val statut = document.getString("statut")
                val valide = document.getBoolean("valide") == true

                val refuse = statut == "refuse"

                val texteStatut = when {
                    refuse -> "❌ REFUSÉ"
                    valide -> "✅ ACTIF"
                    else -> "⏳ EN ATTENTE"
                }

                val bloc = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(12, 12, 12, 12)
                    setBackgroundColor(Color.WHITE)

                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply {
                        setMargins(0, 6, 0, 6)
                    }
                }

                bloc.addView(
                    texte(
                        """
                        👤 $nom

                        🏢 $entreprise

                        📧 $email

                        📞 $telephone

                        📍 $adresse

                        Statut : $texteStatut
                        """.trimIndent(),
                        16f,
                        VERT
                    )
                )

                bloc.addView(
                    texte(
                        when {
                            refuse -> "Ce vendeur a été refusé."
                            valide -> "Ce vendeur est autorisé."
                            else -> "Ce vendeur attend une validation."
                        },
                        15f
                    )
                )

                // ========================================
                // BOUTON VALIDER LE VENDEUR
                // ========================================

                if (!valide || refuse) {

                    bloc.addView(
                        bouton("✅ VALIDER LE VENDEUR") {

                            if (!adminConnecte) {
                                afficherConnexionAdmin()
                                return@bouton
                            }

                            AlertDialog.Builder(this)
                                .setTitle("Validation vendeur")
                                .setMessage(
                                    "Autoriser $nom à devenir vendeur ?"
                                )
                                .setNegativeButton("Annuler", null)
                                .setPositiveButton("VALIDER") { _, _ ->

                                    db.collection("Comptes")
                                        .document(uid)
                                        .update(
                                            mapOf(
                                                "valide" to true,
                                                "statut" to "actif"
                                            )
                                        )
                                        .addOnSuccessListener {
                                            toast("Vendeur validé avec succès")
                                            afficherVendeursAdmin()
                                        }
                                        .addOnFailureListener { erreur ->
                                            toast(
                                                "Erreur : ${erreur.message}"
                                            )
                                        }
                                }
                                .show()
                        }
                    )
                }

                // ========================================
                // BOUTON REFUSER LE VENDEUR
                // ========================================

                if (!refuse) {

                    bloc.addView(
                        bouton("❌ REFUSER LE VENDEUR") {

                            if (!adminConnecte) {
                                afficherConnexionAdmin()
                                return@bouton
                            }

                            AlertDialog.Builder(this)
                                .setTitle("Refuser le vendeur")
                                .setMessage(
                                    "Voulez-vous refuser $nom ?"
                                )
                                .setNegativeButton("Annuler", null)
                                .setPositiveButton("REFUSER") { _, _ ->

                                    db.collection("Comptes")
                                        .document(uid)
                                        .update(
                                            mapOf(
                                                "valide" to false,
                                                "statut" to "refuse"
                                            )
                                        )
                                        .addOnSuccessListener {
                                            toast("Vendeur refusé")
                                            afficherVendeursAdmin()
                                        }
                                        .addOnFailureListener { erreur ->
                                            toast(
                                                "Erreur : ${erreur.message}"
                                            )
                                        }
                                }
                                .show()
                        }
                    )
                }

                page.addView(bloc)
            }

            // ============================================
            // ACTUALISATION ET RETOUR
            // ============================================

            page.addView(
                bouton("🔄 ACTUALISER") {
                    afficherVendeursAdmin()
                }
            )

            page.addView(
                bouton("⬅ RETOUR ADMINISTRATION") {
                    afficherAdministration()
                }
            )

            setContentView(scroll(page))
        }
        .addOnFailureListener { erreur ->
            toast("Erreur Firebase : ${erreur.message}")
        }
}

// ========================================================
// FIN - GESTION DES VENDEURS FIREBASE
// ========================================================

     
// ========================================================  
// ADMIN COMMANDES  
// ========================================================  

private fun afficherCommandesAdmin() {

    val uidAdmin = "1kpZWN50IHhvz4y4OxS60MVjckx1"
    val utilisateur = FirebaseAuth.getInstance().currentUser

    if (utilisateur == null || utilisateur.uid != uidAdmin) {
        toast("Accès réservé à l'administrateur")
        afficherConnexionAdmin()
        return
    }

    val root = layoutBase()
    root.addView(titre("📦 TOUTES LES COMMANDES"))
    root.addView(bouton("⬅ RETOUR À L'ADMINISTRATION") {
        afficherAdministration()
    })

    val zoneListe = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
    }
    root.addView(zoneListe)

    // Installer l'écran une seule fois : évite de rattacher deux fois
    // le même conteneur après la réponse Firebase.
    viderHistoriqueEtAfficher(scroll(root))

    fun chargerCommandesAdmin() {
        zoneListe.removeAllViews()
        zoneListe.addView(texte("⏳ Chargement des commandes...", 16f))

        FirebaseFirestore.getInstance()
            .collection("Commandes")
            .get()
            .addOnSuccessListener { resultat ->
                zoneListe.removeAllViews()

                val documents = resultat.documents.sortedByDescending { doc ->
                    when (val date = doc.get("dateCommande")) {
                        is Number -> date.toLong()
                        is com.google.firebase.Timestamp -> date.toDate().time
                        else -> 0L
                    }
                }

                zoneListe.addView(
                    texte("Nombre de commandes : ${documents.size}", 16f, VERT)
                )

                if (documents.isEmpty()) {
                    zoneListe.addView(
                        texte("Aucune commande enregistrée pour le moment.", 17f, TEXTE)
                    )
                    return@addOnSuccessListener
                }

                for (doc in documents) {
                    val montantTexte = doc.get("montant")?.toString() ?: "0"
                    val montant = montantTexte
                        .replace(" ", "")
                        .replace(",", ".")
                        .toDoubleOrNull()?.toLong() ?: 0L

                    val dateTexte = when (val date = doc.get("dateCommande")) {
                        is Number -> android.text.format.DateFormat.format(
                            "dd/MM/yyyy HH:mm", date.toLong()
                        ).toString()
                        is com.google.firebase.Timestamp -> android.text.format.DateFormat.format(
                            "dd/MM/yyyy HH:mm", date.toDate()
                        ).toString()
                        else -> "Date non renseignée"
                    }

                    val client = doc.getString("client") ?: "Non renseigné"
                    val telephone = doc.getString("telephone") ?: "Non renseigné"
                    val adresse = doc.getString("adresse") ?: "Non renseignée"
                    val produit = doc.getString("produit") ?: "Non renseigné"
                    val paiement = doc.getString("paiement") ?: "Non renseigné"
                    val statut = doc.getString("statut") ?: "Nouvelle"
                    val vendeurId = doc.getString("vendeurId") ?: "Non renseigné"

                    val bloc = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        setPadding(18, 18, 18, 18)
                        setBackgroundColor(Color.WHITE)
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply { setMargins(0, 8, 0, 12) }
                    }

                    bloc.addView(texte("📦 Commande #${doc.id}", 17f, VERT))
                    bloc.addView(texte("👤 Client : $client", 15f, TEXTE))
                    bloc.addView(texte("📞 Téléphone : $telephone", 15f, TEXTE))
                    bloc.addView(texte("📍 Adresse : $adresse", 15f, TEXTE))
                    bloc.addView(texte("🛍️ Produits : $produit", 15f, TEXTE))
                    bloc.addView(texte("💰 Montant : ${formaterNombre(montant.toInt())} FCFA", 15f, TEXTE))
                    bloc.addView(texte("💳 Paiement : $paiement", 15f, TEXTE))
                    bloc.addView(texte("📌 Statut : $statut", 15f, TEXTE))
                    bloc.addView(texte("🏪 Identifiant vendeur : $vendeurId", 13f, TEXTE))
                    bloc.addView(texte("🗓️ Date : $dateTexte", 13f, TEXTE))

                    val statuts = arrayOf(
                        "Nouvelle",
                        "Confirmée",
                        "En préparation",
                        "Attribuée au livreur",
                        "En cours de livraison",
                        "Livrée",
                        "Annulée"
                    )

                    bloc.addView(bouton("✏️ MODIFIER LE STATUT") {
                        android.app.AlertDialog.Builder(this)
                            .setTitle("Statut de la commande")
                            .setItems(statuts) { _, choix ->
                                val nouveauStatut = statuts[choix]
                                FirebaseFirestore.getInstance()
                                    .collection("Commandes")
                                    .document(doc.id)
                                    .update("statut", nouveauStatut)
                                    .addOnSuccessListener {
                                        toast("Statut mis à jour")
                                        chargerCommandesAdmin()
                                    }
                                    .addOnFailureListener { erreur ->
                                        toast("Modification impossible : ${erreur.localizedMessage}")
                                    }
                            }
                            .setNegativeButton("ANNULER", null)
                            .show()
                    })

                    if (statut.trim().equals("Livrée", ignoreCase = true)) {
                        bloc.addView(bouton("🗑️ SUPPRIMER CETTE COMMANDE") {
                            proposerSuppressionCommandeLivree(doc.id) { chargerCommandesAdmin() }
                        })
                    }
                    zoneListe.addView(bloc)
                }
            }
            .addOnFailureListener { erreur ->
                zoneListe.removeAllViews()
                zoneListe.addView(
                    texte(
                        "Impossible de charger les commandes.\n${erreur.localizedMessage ?: "Erreur inconnue"}",
                        15f,
                        Color.RED
                    )
                )
                zoneListe.addView(boutonVert("🔄 RÉESSAYER") {
                    chargerCommandesAdmin()
                })
            }
    }

    root.addView(boutonVert("🔄 ACTUALISER LES COMMANDES") {
        chargerCommandesAdmin()
    })
    chargerCommandesAdmin()
}

// ADMIN EVENEMENTS  
// ========================================================  

private fun afficherEvenementsAdmin() {
    val root = layoutBase()
    root.addView(titre("🔔 Notifications administrateur"))
    root.addView(bouton("Actualiser") { afficherEvenementsAdmin() })
    val chargement = texte("Chargement des notifications...", 14f)
    root.addView(chargement)
    db.collection("NotificationsAdmin")
        .orderBy("date", com.google.firebase.firestore.Query.Direction.DESCENDING)
        .limit(50).get()
        .addOnSuccessListener { result ->
            root.removeView(chargement)
            if (result.isEmpty) root.addView(texte("Aucune notification cloud.", 15f))
            result.documents.forEach { doc ->
                val bloc = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(12, 12, 12, 12)
                    setBackgroundColor(Color.WHITE)
                }
                bloc.addView(texte(doc.getString("titre") ?: "Notification", 16f, VERT))
                bloc.addView(texte(doc.getString("message") ?: "", 14f))
                root.addView(bloc)
            }
        }
        .addOnFailureListener { erreur ->
            chargement.text = "Notifications non disponibles : ${erreur.localizedMessage}"
        }

    if (evenementsAdmin.isNotEmpty()) {
        root.addView(texte("Historique local", 17f, VERT))
        evenementsAdmin.asReversed().forEach { evenement ->
            root.addView(texte("🔔 $evenement", 15f))
        }
    }
    setContentView(scroll(root))
}

// ========================================================  
// CONTACT  
// ========================================================  

private fun afficherContact() {  

    val root =  
        layoutBase()  

    root.addView(  
        titre(  
            "📞 Contact Vie Espoir Marketing"  
        )  
    )  

    root.addView(  
        texte(  
            """  
            🟠 Orange / Wave  
            $ORANGE_WAVE  
              
            🟡 MTN  
            $MTN  
            """.trimIndent(),  
            19f,  
            VERT  
        ).apply {  

            gravity =  
                Gravity.CENTER  

            typeface =  
                Typeface.DEFAULT_BOLD  

            setBackgroundColor(  
                Color.WHITE  
            )  
        }  
    )  

    root.addView(  
        boutonVert(  
            "📞 Appeler Orange / Wave"  
        ) {  

            appelerNumero(  
                ORANGE_WAVE  
            )  
        }  
    )  

    root.addView(  
        boutonVert(  
            "📞 Appeler MTN"  
        ) {  

            appelerNumero(  
                MTN  
            )  
        }  
    )  

    root.addView(  
        bouton(  
            "💬 WhatsApp"  
        ) {  

            ouvrirWhatsApp(  
                ORANGE_WAVE  
            )  
        }  
    )  

    setContentView(  
        scroll(root)  
    )  
}  

// ========================================================  
// APPEL  
// ========================================================  

private fun appelerNumero(  
    numero: String  
) {  

    try {  

        startActivity(  
            Intent(  
                Intent.ACTION_DIAL,  
                Uri.parse(  
                    "tel:$numero"  
                )  
            )  
        )  

    } catch (_: Exception) {  

        toast(  
            "Impossible d'ouvrir le téléphone"  
        )  
    }  
}  

// ========================================================  
// WHATSAPP  
// ========================================================  

private fun ouvrirWhatsApp(  
    numero: String  
) {  

    val propre =  
        numero  
            .replace(  
                "+",  
                ""  
            )  
            .replace(  
                " ",  
                ""  
            )  

    val international =  
        if (  
            propre.startsWith("0")  
        ) {  
            "225$propre"  
        } else {  
            propre  
        }  

    try {  

        startActivity(  
            Intent(  
                Intent.ACTION_VIEW,  
                Uri.parse(  
                    "https://wa.me/$international"  
                )  
            )  
        )  

    } catch (_: Exception) {  

        toast(  
            "WhatsApp n'est pas disponible"  
        )  
    }  
}  


 // ========================================================
 // VIE ESPOIR MARKETING
 // PARTAGE PUBLICITAIRE AUTOMATIQUE
 // PHOTO + NOM + PRIX + BOUTIQUE + CONTACT
 // ========================================================

private fun partagerProduit(produit: Produit) {

    val prix = (produit.prixPromotionnel.takeIf { it.isNotBlank() } ?: produit.prix)
        .replace(" ", "")
        .replace(",", "")
        .toIntOrNull() ?: 0

    val photo = produit.images.firstOrNull {
        it.isNotBlank()
    }

    val lienProduitBoutique =
        "https://vie-espoir-marketing.web.app/?produit=${Uri.encode(produit.id)}"

    val textePartage = """
        🛍️ VIE ESPOIR MARKETING
        📦 Produit : ${produit.nom}
        💰 Prix : ${formaterNombre(prix)} FCFA
        🏬 Boutique : ${produit.entreprise}
        📝 ${produit.description}
        🔗 Voir ce produit : $lienProduitBoutique
        📞 Contact : $ORANGE_WAVE
    """.trimIndent()

    toast("Création de l'affiche publicitaire...")

    Thread {
        try {

            // ============================================
            // 1. CHARGER LA PHOTO DU PRODUIT
            // ============================================

            val photoBitmap: Bitmap? = if (photo == null) {
                null
            } else if (
                photo.startsWith("https://") ||
                photo.startsWith("http://")
            ) {
                val connexion =
                    URL(photo).openConnection() as HttpURLConnection

                try {
                    connexion.connectTimeout = 15000
                    connexion.readTimeout = 20000
                    connexion.connect()

                    if (connexion.responseCode !in 200..299) {
                        throw Exception("Photo inaccessible")
                    }

                    connexion.inputStream.use {
                        BitmapFactory.decodeStream(it)
                    }
                } finally {
                    connexion.disconnect()
                }

            } else {
                val uri = Uri.parse(photo)

                when (uri.scheme) {
                    "content" ->
                        contentResolver.openInputStream(uri)?.use {
                            BitmapFactory.decodeStream(it)
                        }

                    "file" ->
                        BitmapFactory.decodeFile(uri.path ?: "")

                    else ->
                        BitmapFactory.decodeFile(photo)
                }
            }
// ========================================================
// VIE ESPOIR MARKETING
// VERIFICATION PHOTO AVANT PARTAGE PUBLICITAIRE
// FACEBOOK - WHATSAPP
// ========================================================

if (photoBitmap == null) {

    Log.e(
        "PARTAGE_PRODUIT",
        "Photo absente ou impossible à décoder : $photo"
    )

    runOnUiThread {
        toast(
            "Impossible de charger la photo du produit"
        )
    }

    return@Thread
}

// ========================================================
// FIN VERIFICATION PHOTO
// ========================================================


            // ============================================
            // 2. CRÉER L'AFFICHE
            // ============================================

            val largeur = 1080
            val hauteur = 1500

            val affiche = Bitmap.createBitmap(
                largeur,
                hauteur,
                Bitmap.Config.ARGB_8888
            )

            val canvas = Canvas(affiche)

            canvas.drawColor(Color.WHITE)

            val peinture = Paint(
                Paint.ANTI_ALIAS_FLAG
            )

            // Bandeau vert
            peinture.color = Color.rgb(20, 125, 65)

            canvas.drawRect(
                0f, 0f,
                largeur.toFloat(), 170f,
                peinture
            )

            peinture.color = Color.WHITE
            peinture.textSize = 54f
            peinture.typeface = Typeface.create(
                Typeface.DEFAULT,
                Typeface.BOLD
            )
            peinture.textAlign = Paint.Align.CENTER

            canvas.drawText(
                "VIE ESPOIR MARKETING",
                540f,
                105f,
                peinture
            )

            // ============================================
            // 3. AFFICHER LA PHOTO
            // ============================================

            if (photoBitmap != null) {

                val zone = RectF(
                    60f, 205f,
                    1020f, 880f
                )

                val ratio = minOf(
                    zone.width() / photoBitmap.width,
                    zone.height() / photoBitmap.height
                )

                val w = photoBitmap.width * ratio
                val h = photoBitmap.height * ratio

                val destination = RectF(
                    zone.centerX() - w / 2,
                    zone.centerY() - h / 2,
                    zone.centerX() + w / 2,
                    zone.centerY() + h / 2
                )

                peinture.color = Color.WHITE

                canvas.drawBitmap(
                    photoBitmap,
                    null,
                    destination,
                    peinture
                )
            }

            // ============================================
            // 4. ÉCRIRE LES INFORMATIONS
            // ============================================

            peinture.textAlign = Paint.Align.LEFT
            peinture.color = Color.BLACK
            peinture.typeface = Typeface.create(
                Typeface.DEFAULT,
                Typeface.BOLD
            )

            fun ecrire(
                texte: String,
                y: Float,
                taille: Float,
                couleur: Int = Color.BLACK
            ) {
                peinture.textSize = taille
                peinture.color = couleur

                val maximum = 940f

                val affichage = TextUtils.ellipsize(
                    texte,
                    android.text.TextPaint(peinture),
                    maximum,
                    TextUtils.TruncateAt.END
                ).toString()

                canvas.drawText(
                    affichage,
                    70f,
                    y,
                    peinture
                )
            }

            ecrire(
                "Produit : ${produit.nom}",
                960f,
                48f
            )

            ecrire(
                "Prix : ${formaterNombre(prix)} FCFA",
                1040f,
                60f,
                Color.rgb(20, 125, 65)
            )

            ecrire(
                "Boutique : ${produit.entreprise}",
                1120f,
                43f
            )

            ecrire(
                produit.description,
                1200f,
                36f
            )

            ecrire(
                "Contact : $ORANGE_WAVE",
                1280f,
                43f
            )

            // Bandeau inférieur
            peinture.color = Color.rgb(20, 125, 65)

            canvas.drawRect(
                0f, 1370f,
                1080f, 1500f,
                peinture
            )

            peinture.color = Color.WHITE
            peinture.textAlign = Paint.Align.CENTER
            peinture.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)

            peinture.textSize = 31f
            canvas.drawText(
                "OUVREZ NOTRE BOUTIQUE EN LIGNE",
                540f,
                1418f,
                peinture
            )

            peinture.textSize = 29f
            canvas.drawText(
                "vie-espoir-marketing.web.app",
                540f,
                1472f,
                peinture
            )

            // Lien produit imprimé sur l'affiche pour conserver l'accès direct.
            peinture.color = Color.rgb(20, 125, 65)
            peinture.textAlign = Paint.Align.LEFT
            peinture.textSize = 22f
            canvas.drawText(
                lienProduitBoutique,
                70f,
                1340f,
                peinture
            )

            // ============================================
            // 5. ENREGISTRER L'AFFICHE
            // ============================================

            val dossier = File(cacheDir, "partages")
            dossier.mkdirs()

            val fichier = File(
                dossier,
                "affiche_${System.currentTimeMillis()}.jpg"
            )

            FileOutputStream(fichier).use {
                if (!affiche.compress(
                        Bitmap.CompressFormat.JPEG,
                        90,
                        it
                    )
                ) {
                    throw Exception("Enregistrement impossible")
                }
            }

            val uriPartage =
                androidx.core.content.FileProvider.getUriForFile(
                    this,
                    "$packageName.fileprovider",
                    fichier
                )

     
            
            // ========================================================
            // VIE ESPOIR MARKETING
            // 6. PARTAGER SUR LES RESEAUX SOCIAUX
            // PHOTO PUBLICITAIRE + LIEN OFFICIEL APK
            // VERSION CORRIGEE SANS DOUBLON
            // ========================================================

            runOnUiThread {

                val intentPartage =
                    Intent(Intent.ACTION_SEND).apply {

                        type = "image/jpeg"

                        // ============================================
                        // PHOTO PUBLICITAIRE DU PRODUIT
                        // ============================================

                        putExtra(
                            Intent.EXTRA_STREAM,
                            uriPartage
                        )

                        // ============================================
                        // TEXTE + LIEN DIRECT VERS LA BOUTIQUE EN LIGNE
                        // Facebook peut afficher le texte différemment selon le mode
                        // de partage ; le lien est donc aussi imprimé sur l'affiche.
                        putExtra(
                            Intent.EXTRA_TEXT,
                            """
                            🛍️ VIE ESPOIR MARKETING
                            📦 Produit : ${produit.nom}
                            💰 Prix : ${formaterNombre(prix)} FCFA

                            Découvrez directement ce produit dans notre boutique :
                            $lienProduitBoutique

                            📞 Contact : $ORANGE_WAVE
                            """.trimIndent()
                        )

                        // ============================================
                        // AUTORISATION DE LECTURE PHOTO
                        // ============================================

                        clipData = ClipData.newUri(
                            contentResolver,
                            "Photo du produit",
                            uriPartage
                        )

                        addFlags(
                            Intent.FLAG_GRANT_READ_URI_PERMISSION
                        )
                    }

                // ================================================
                // OUVRIR WHATSAPP, FACEBOOK ET AUTRES APPLICATIONS
                // ================================================

                try {

                    startActivity(
                        Intent.createChooser(
                            intentPartage,
                            "Partager le produit"
                        )
                    )

                } catch (e: Exception) {

                    Log.e(
                        "PARTAGE_PRODUIT",
                        "Erreur ouverture du partage",
                        e
                    )

                    toast(
                        "Impossible de partager le produit"
                    )
                }
            }

            // ========================================================
            // FIN PARTAGE PHOTO + LIEN APK
            // ========================================================

        } catch (e: Exception) {

            // ====================================================
            // ERREUR DE CREATION DE L'AFFICHE PUBLICITAIRE
            // ====================================================

            Log.e(
                "PARTAGE_PRODUIT",
                "Erreur de création de l'affiche",
                e
            )

            runOnUiThread {

                toast(
                    "Erreur de création de l'affiche"
                )
            }
        }

    }.start()

}

// ========================================================
// FIN DE LA FONCTION PARTAGE PUBLICITAIRE
// VIE ESPOIR MARKETING
// ========================================================


// ========================================================
// PARTAGE TEXTE SI PHOTO ABSENTE
// ========================================================

private fun partagerTexteProduit(texte: String) {

    val intent = Intent(Intent.ACTION_SEND).apply {

        type = "text/plain"

        putExtra(
            Intent.EXTRA_TEXT,
            texte
        )
    }

    startActivity(
        Intent.createChooser(
            intent,
            "Partager le produit"
        )
    )
}

// ========================================================
// FIN PARTAGE PRODUIT
// ========================================================

// ========================================================
// VIE ESPOIR MARKETING
// PARTAGER LA BOUTIQUE EN LIGNE
// TELECHARGEMENT FACULTATIF
// ========================================================

private fun partagerApplication() {

    val lienBoutique =
        "https://vie-espoir-marketing.web.app"

    val textePartage = """
        🦁 VIE ESPOIR MARKETING

        🛍️ Découvrez notre boutique en ligne !

        📦 Découvrez nos produits
        🛒 Consultez notre boutique
        💳 Découvrez nos offres
        🚚 Découvrez nos services

        🌍 Ouvrez directement notre boutique ici :

        $lienBoutique

        📲 Vous pourrez télécharger notre application
        depuis la page d'accueil si vous le souhaitez.

        Bienvenue chez VIE ESPOIR MARKETING !
    """.trimIndent()

    try {

        val intentPartage =
            Intent(Intent.ACTION_SEND).apply {

                type = "text/plain"

                putExtra(
                    Intent.EXTRA_TEXT,
                    textePartage
                )
            }

        startActivity(
            Intent.createChooser(
                intentPartage,
                "Partager Vie Espoir Marketing"
            )
        )

    } catch (e: Exception) {

        Log.e(
            "PARTAGE_APPLICATION",
            "Erreur partage application",
            e
        )

        Toast.makeText(
            this,
            "Impossible de partager la boutique",
            Toast.LENGTH_LONG
        ).show()
    }
}

// ========================================================
// FIN PARTAGE APPLICATION
// ========================================================


// ========================================================  
// QUITTER  
// ========================================================  

private fun confirmerQuitter() {  

    AlertDialog.Builder(this)  
        .setTitle(  
            "🚪 Quitter"  
        )  
        .setMessage(  
            "Voulez-vous vraiment quitter Vie Espoir Marketing ?"  
        )  
        .setNegativeButton(  
            "Annuler",  
            null  
        )  
        .setPositiveButton(  
            "Quitter"  
        ) { _, _ ->  

            finishAffinity()  
        }  
        .show()  
}  

// ========================================================  
// COMPTE ACTUEL  
// ========================================================  

private fun compteActuel(): Compte? {  

    if (  
        compteConnecteId.isEmpty()  
    ) {  
        return null  
    }  

    return comptes.find {  
        it.id ==  
            compteConnecteId  
    }  
}  

// ========================================================  
// 7 JOURS GRATUITS  
// ========================================================  

private fun joursGratuitsRestants(  
    compte: Compte  
): Long {  

    val septJours =  
        7L *  
        24L *  
        60L *  
        60L *  
        1000L  

    val fin =  
        compte.dateCreation +  
        septJours  

    val restant =  
        fin -  
        System.currentTimeMillis()  

    if (restant <= 0) {  
        return 0  
    }  

    return (  
        restant /  
        (  
            24L *  
            60L *  
            60L *  
            1000L  
        )  
    ) + 1  
}  

private fun vendeurPeutUtiliser(): Boolean {  

    val compte =  
        compteActuel()  
            ?: return false  

    if (!compte.valide) {  
        return false  
    }  

    /*  
     * Les 7 jours gratuits sont conservés.  
     * Après les 7 jours, l'écran abonnement est proposé.  
     */  
    return joursGratuitsRestants(  
        compte  
    ) > 0  
}  

// ========================================================  
// EVENEMENTS ADMIN  
// ========================================================  

private fun enregistrerEvenement(  
    evenement: String  
) {  

    val ligne =  
        "${System.currentTimeMillis()} — $evenement"  

    evenementsAdmin.add(  
        ligne  
    )  

    prefs.edit()  
        .putString(  
            EVENTS_KEY,  
            JSONArray(  
                evenementsAdmin  
            ).toString()  
        )  
        .apply()  
}  

// ========================================================  
// FORMATAGE  
// ========================================================  
 

// ========================================================
// SAUVEGARDE DES PRODUITS FIREBASE
// VIE ESPOIR MARKETING
// Attribution automatique au vendeur connecté
// ========================================================

private fun sauvegarderProduits() {

    // Sauvegarde locale
    sauvegarderProduitsLocalement()

    // Vérifier le vendeur connecté
    val utilisateur = FirebaseAuth.getInstance().currentUser

    if (utilisateur == null) {
        toast("Veuillez vous connecter avant de publier un produit.")
        return
    }

    val uidVendeur = utilisateur.uid

    // Récupérer uniquement les produits de ce vendeur
    val donneesProduits = produits.filter {
        it.vendeurId == uidVendeur
    }.toList()

    if (donneesProduits.isEmpty()) {
        android.util.Log.d(
            "FIREBASE_PRODUITS",
            "Aucun produit à sauvegarder pour ce vendeur."
        )
        return
    }

    Thread {

        for (produit in donneesProduits) {

            try {

                val imagesEnLigne = mutableListOf<String>()

                // Envoyer les images sur Cloudinary
                for (image in produit.images.toList()) {

                    val url = if (
                        image.startsWith("https://") ||
                        image.startsWith("http://")
                    ) {
                        image
                    } else {
                        envoyerPhotoCloudinary(image)
                    }

                    if (url.isNotBlank()) {
                        imagesEnLigne.add(url)
                    }
                }

                // Envoyer la vidéo de présentation si elle existe
                val videoEnLigne = if (produit.videoUrl.isNotBlank()) {
                    if (produit.videoUrl.startsWith("https://") ||
                        produit.videoUrl.startsWith("http://")) produit.videoUrl
                    else envoyerVideoCloudinary(produit.videoUrl)
                } else ""

                // Préparer les informations du produit
                val donnees = hashMapOf<String, Any>(
                    "id" to produit.id,
                    "nom" to produit.nom,
                    "prix" to produit.prix,
                    "categorie" to produit.categorie,
                    "famille" to produit.famille,
                    "stock" to produit.stock,
                    "description" to produit.description,
                    "images" to imagesEnLigne,
                    "videoUrl" to videoEnLigne,
                    "vendeur" to produit.vendeur,
                    "entreprise" to produit.entreprise,

                    // IDENTIFICATION AUTOMATIQUE DU VENDEUR
                    "vendeurId" to uidVendeur,

                    "actif" to produit.actif
                )

                db.collection("Produits")
                    .document(produit.id)
                    .set(donnees)
                    .addOnSuccessListener {

                        produit.images.clear()
                        produit.images.addAll(imagesEnLigne)

                        sauvegarderProduitsLocalement()

                        android.util.Log.d(
                            "FIREBASE_PRODUITS",
                            "Produit enregistré : ${produit.nom}, vendeur : $uidVendeur"
                        )

                        toast(
                            "Produit enregistré : ${produit.nom}"
                        )
                    }
                    .addOnFailureListener { erreur ->

                        android.util.Log.e(
                            "FIREBASE_PRODUITS",
                            "Erreur Firebase : ${produit.nom}",
                            erreur
                        )

                        toast(
                            "Erreur Firebase : ${erreur.localizedMessage}"
                        )
                    }

            } catch (e: Exception) {

                android.util.Log.e(
                    "CLOUDINARY_PHOTOS",
                    "Échec pour ${produit.nom}",
                    e
                )

                runOnUiThread {
                    toast(
                        "Échec d'envoi des photos de ${produit.nom}"
                    )
                }
            }
        }

    }.start()
}



// ========================================================
// SAUVEGARDE LOCALE UNIQUEMENT
// ========================================================

private fun sauvegarderProduitsLocalement() {
    val tableau = org.json.JSONArray()

    for (produit in produits) {
        val images = org.json.JSONArray()

        for (image in produit.images) {
            images.put(image)
        }

        tableau.put(
            org.json.JSONObject().apply {
                put("id", produit.id)
                put("nom", produit.nom)
                put("prix", produit.prix)
                put("categorie", produit.categorie)
                put("famille", produit.famille.ifEmpty { produit.categorie })
                put("stock", produit.stock)
                put("description", produit.description)
                put("images", images)
                put("videoUrl", produit.videoUrl)
                put("videoMiniature", produit.videoMiniature)
                put("prixPromotionnel", produit.prixPromotionnel)
                put("marque", produit.marque)
                put("reference", produit.reference)
                put("variantes", produit.variantes)
                put("vendeur", produit.vendeur)
                put("entreprise", produit.entreprise)
            }
        )
    }

    prefs.edit()
        .putString(PRODUCTS_KEY, tableau.toString())
        .apply()
}



// ========================================================  
// SAUVEGARDE PANIER  
// ========================================================  

private fun sauvegarderPanier() {  

    val tableau =  
        JSONArray()  

    for (item in panier) {  

        val images =  
            JSONArray()  

        for (  
            image in item.images  
        ) {  

            images.put(  
                image  
            )  
        }  

        tableau.put(  
            JSONObject().apply {  

                put(  
                    "produitId",  
                    item.produitId  
                )  

                put(  
                    "nom",  
                    item.nom  
                )  

                put(  
                    "prix",  
                    item.prix  
                )  

                put(  
                    "quantite",  
                    item.quantite  
                )  

                put(  
                    "images",  
                    images  
                )  
            }  
        )  
    }  

    prefs.edit()  
        .putString(  
            CART_KEY,  
            tableau.toString()  
        )  
        .apply()  
}  

// ========================================================
// VIE ESPOIR MARKETING
// SAUVEGARDE COMPLETE DES COMMANDES
// SAUVEGARDE LOCALE
// ========================================================

private fun sauvegarderCommandes() {

    val tableau = JSONArray()

    for (commande in commandes) {

        tableau.put(
            JSONObject().apply {

                put("id", commande.id)

                put("clientId", commande.clientId)

                put("client", commande.client)

                put("telephone", commande.telephone)

                put("adresse", commande.adresse)

                put("produit", commande.produit)

                put("montant", commande.montant)

                put("paiement", commande.paiement)

                put("statut", commande.statut)

                put("vendeurId", commande.vendeurId)

                put("dateCommande", commande.dateCommande)
            }
        )
    }

    prefs.edit()
        .putString(
            ORDERS_KEY,
            tableau.toString()
        )
        .apply()
}


// ========================================================  
// SAUVEGARDE COMPTES  
// ========================================================  

private fun sauvegarderComptes() {  

    val tableau =  
        JSONArray()  

    for (  
        compte in comptes  
    ) {  

        tableau.put(  
            JSONObject().apply {  

                put(  
                    "id",  
                    compte.id  
                )  

                put(  
                    "nom",  
                    compte.nom  
                )  

                put(  
                    "entreprise",  
                    compte.entreprise  
                )  

                put(  
                    "email",  
                    compte.email  
                )  

                put(  
                    "telephone",  
                    compte.telephone  
                )  

                put(  
                    "adresse",  
                    compte.adresse  
                )  

                put(  
                    "motDePasse",  
                    compte.motDePasse  
                )  

                put(  
                    "type",  
                    compte.type  
                )  

                put(  
                    "dateCreation",  
                    compte.dateCreation  
                )  

                put(  
                    "valide",  
                    compte.valide  
                )  
            }  
        )  
    }  

    prefs.edit()  
        .putString(  
            ACCOUNTS_KEY,  
            tableau.toString()  
        )  
        .apply()  
}  

// ========================================================  
// CHARGEMENT DES DONNÉES  
// ========================================================  

private fun chargerDonnees() {  

    produits.clear()  
    panier.clear()  
    commandes.clear()  
    comptes.clear()  
    evenementsAdmin.clear()  

    // ====================================================  
    // PRODUITS  
    // ====================================================  

    val produitsJson =  
        prefs.getString(  
            PRODUCTS_KEY,  
            null  
        )  

    if (  
        !produitsJson.isNullOrEmpty()  
    ) {  

        try {  

            val tableau =  
                JSONArray(  
                    produitsJson  
                )  

            for (  
                i in 0 until tableau.length()  
            ) {  

                val objet =  
                    tableau  
                        .getJSONObject(i)  

                val images =  
                    mutableListOf<String>()  

                val imagesJson =  
                    objet.optJSONArray(  
                        "images"  
                    )  

                if (  
                    imagesJson != null  
                ) {  

                    for (  
                        j in 0 until  
                            imagesJson.length()  
                    ) {  

                        val image =  
                            imagesJson  
                                .optString(  
                                    j  
                                )  

                        if (  
                            image.isNotEmpty()  
                        ) {  

                            images.add(  
                                image  
                            )  
                        }  
                    }  
                }  

                /*  
                 * COMPATIBILITÉ ANCIEN FORMAT  
                 */  

                if (  
                    images.isEmpty()  
                ) {  

                    val ancienneImage =  
                        objet.optString(  
                            "image",  
                            ""  
                        )  

                    if (  
                        ancienneImage.isNotEmpty()  
                    ) {  

                        images.add(  
                            ancienneImage  
                        )  
                    }  
                }  

                val id =  
                    objet.optString(  
                        "id",  
                        System.currentTimeMillis()  
                            .toString()  
                    )  

                produits.add(  
                    Produit(  
                        id =  
                            id,  

                        nom =  
                            objet.optString(  
                                "nom",  
                                ""  
                            ),  

                        prix =  
                            objet.optString(  
                                "prix",  
                                "0"  
                            ),  

                        categorie =  
                            objet.optString(  
                                "categorie",  
                                "Autres"  
                            ),  


                        famille = objet.optString("famille", objet.optString("categorie", "Autres")),
                        stock =  
                            objet.optInt(  
                                "stock",  
                                0  
                            ),  

                        description =  
                            objet.optString(  
                                "description",  
                                ""  
                            ),  

                        images =  
                            images,  

                        vendeur =  
                            objet.optString(  
                                "vendeur",  
                                ""  
                            ),  

                        entreprise =  
                            objet.optString(  
                                "entreprise",  
                                ""  
                            )  
                    )  
                )  
            }  

        } catch (_: Exception) {  
        }  
    }  

    // ====================================================  
    // PANIER  
    // ====================================================  

    val panierJson =  
        prefs.getString(  
            CART_KEY,  
            null  
        )  

    if (  
        !panierJson.isNullOrEmpty()  
    ) {  

        try {  

            val tableau =  
                JSONArray(  
                    panierJson  
                )  

            for (  
                i in 0 until tableau.length()  
            ) {  

                val objet =  
                    tableau  
                        .getJSONObject(i)  

                val images =  
                    mutableListOf<String>()  

                val imagesJson =  
                    objet.optJSONArray(  
                        "images"  
                    )  

                if (  
                    imagesJson != null  
                ) {  

                    for (  
                        j in 0 until  
                            imagesJson.length()  
                    ) {  

                        images.add(  
                            imagesJson.optString(  
                                j  
                            )  
                        )  
                    }  
                }  

                panier.add(  
                    PanierItem(  
                        produitId =  
                            objet.optString(  
                                "produitId"  
                            ),  

                        nom =  
                            objet.optString(  
                                "nom"  
                            ),  

                        prix =  
                            objet.optInt(  
                                "prix",  
                                0  
                            ),  

                        quantite =  
                            objet.optInt(  
                                "quantite",  
                                1  
                            ),  

                        images =  
                            images  
                    )  
                )  
            }  

        } catch (_: Exception) {  
        }  
    }  

    // ====================================================  
    // COMMANDES  
    // ====================================================  

    val commandesJson =  
        prefs.getString(  
            ORDERS_KEY,  
            null  
        )  

    if (  
        !commandesJson.isNullOrEmpty()  
    ) {  

        try {  

            val tableau =  
                JSONArray(  
                    commandesJson  
                )  

            for (  
                i in 0 until  
                    tableau.length()  
            ) {  

                val objet =  
                    tableau  
                        .getJSONObject(i)  

                commandes.add(  
                    Commande(  
                        id =  
                            objet.optString(  
                                "id"  
                            ),  

                        client =  
                            objet.optString(  
                                "client"  
                            ),  

                        telephone =  
                            objet.optString(  
                                "telephone"  
                            ),  

                        produit =  
                            objet.optString(  
                                "produit"  
                            ),  

                        montant =  
                            objet.optString(  
                                "montant"  
                            ),  

                        paiement =  
                            objet.optString(  
                                "paiement",  
                                "Non défini"  
                            ),  

                        statut =  
                            objet.optString(  
                                "statut",  
                                "Nouvelle"  
                            )  
                    )  
                )  
            }  

        } catch (_: Exception) {  
        }  
    }  

    // ====================================================
    // COMPTES
    // ====================================================

    val comptesJson = prefs.getString(
        ACCOUNTS_KEY,
        null
    )

    if (!comptesJson.isNullOrEmpty()) {
        try {
            val tableau = JSONArray(comptesJson)

            for (i in 0 until tableau.length()) {
                val objet = tableau.getJSONObject(i)

                comptes.add(
                    Compte(
                        id = objet.optString("id"),
                        nom = objet.optString("nom"),
                        entreprise = objet.optString("entreprise"),
                        email = objet.optString("email"),
                        telephone = objet.optString("telephone"),
                        adresse = objet.optString("adresse"),
                        motDePasse = objet.optString("motDePasse"),
                        pays = objet.optString("pays"),
                        ville = objet.optString("ville"),
                        commune = objet.optString("commune"),
                        quartier = objet.optString("quartier"),
                        adressePrecise = objet.optString("adressePrecise"),
                        type = objet.optString("type", "VENDEUR"),
                        dateCreation = objet.optLong(
                            "dateCreation",
                            System.currentTimeMillis()
                        ),
                        valide = objet.optBoolean("valide", false)
                    )
                )
            }
        } catch (e: Exception) {
            android.util.Log.e(
                "CHARGEMENT_COMPTES",
                "Erreur de lecture des comptes",
                e
            )
        }
    }


    // ====================================================  
    // EVENEMENTS  
    // ====================================================  

    val eventsJson =  
        prefs.getString(  
            EVENTS_KEY,  
            null  
        )  

    if (  
        !eventsJson.isNullOrEmpty()  
    ) {  

        try {  

            val tableau =  
                JSONArray(  
                    eventsJson  
                )  

            for (  
                i in 0 until  
                    tableau.length()  
            ) {  

                evenementsAdmin.add(  
                    tableau.optString(  
                        i  
                    )  
                )  
            }  

        } catch (_: Exception) {  
        }  
    }  
}

}