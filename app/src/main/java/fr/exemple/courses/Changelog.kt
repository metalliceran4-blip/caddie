package fr.exemple.courses

object Changelog {
    val entries = listOf(
        "3.4" to listOf("Capture du panier magasin refaite : fonctionne aussi dans les cadres (iframes) des catalogues, détecte le nom par plusieurs méthodes, et te demande le nom si elle ne le trouve pas", "Plus de blocage selon le site : la capture s'applique à tout catalogue ouvert dans l'appli"),
        "3.3" to listOf("Correction : le pont entre le lecteur et l'appli est installé avant le chargement de la page (capture du panier et mode toucher)", "Message « Capture du panier magasin prête » pour confirmer que la capture est active"),
        "3.2" to listOf("Capture du panier magasin : quand tu ajoutes un article au panier sur le site du magasin (dans le lecteur de l'appli), il est ajouté à ton panier Caddie avec son prix", "Réglage pour activer ou désactiver cette capture"),
        "3.1" to listOf("Catalogues en images (non PDF) : détection des pages, lecteur intégré avec scan", "Diagnostic partageable : appui long sur le titre du lecteur de catalogue"),
        "3.0" to listOf("Lecteur de catalogue PDF intégré (sans page web) : le PDF est détecté, téléchargé et affiché page par page avec zoom", "Scanner une page du PDF pour ajouter des produits"),
        "2.9" to listOf("Adresses des magasins par défaut affichées, avec un lien Itinéraire"),
        "2.8" to listOf("Choix du magasin par ordre : Gauchy (02430), sinon Harly, sinon Saint-Quentin (02100), vérifié à chaque démarrage"),
        "2.7" to listOf("Panier : sauvegarder, lister, restaurer et vider", "Magasins par défaut autour de Gauchy (02430) : Leclerc Harly, Intermarché Gauchy, Grand Frais Saint-Quentin", "Offres Grand Frais lisibles directement avec un bouton + pour les ajouter"),
        "2.6" to listOf("Mode « toucher un produit » dans le lecteur : un appui sur une offre l'ajoute à la liste"),
        "2.5" to listOf("Correction de la compilation de la version 2.4"),
        "2.4" to listOf(
            "Panier détaillé (bouton 🛒) : articles par rayon, quantités, prix, total estimé, partage de la liste",
            "Prix optionnel à l'ajout depuis un catalogue, modifiable ensuite dans le panier",
            "Les articles gardent leur source (enseigne du catalogue)",
            "Scanner : le texte des pages web est lu directement, l'OCR sert pour les pages en images",
            "Lecteur de catalogue plus robuste (Grand Frais) : meilleure compatibilité, plus de plantage si la page échoue",
            "Nouveautés affichées après chaque mise à jour"
        ),
        "2.3" to listOf("Scanner de page par OCR : touche les lignes à ajouter, produits reconnus présélectionnés"),
        "2.2" to listOf("Lecteur de catalogue intégré", "Ajout d'articles depuis le catalogue avec suggestions"),
        "2.1" to listOf("Catalogues E.Leclerc, Intermarché et Grand Frais actualisés à chaque démarrage, avec logos"),
        "2.0" to listOf("Comparaison des prix relevés (Open Prices) chez Aldi, Leclerc et Intermarché"),
        "1.9" to listOf("Synchronisation entre téléphones via GitHub")
    )

    private fun key(v: String): Int {
        val p = v.split('.').map { it.toIntOrNull() ?: 0 }
        return p.getOrElse(0) { 0 } * 1000 + p.getOrElse(1) { 0 }
    }

    fun since(old: String, cur: String) = entries.filter { key(it.first) > key(old) && key(it.first) <= key(cur) }
}
