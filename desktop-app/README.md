# VIE ESPOIR MARKETING — version Windows

Cette application ouvre la boutique officielle dans une fenêtre Windows dédiée :
https://vie-espoir-marketing.web.app

Elle ne remplace pas l'application Android et ne possède pas de base de données séparée.
Les produits, commandes, clients et images restent ceux de la boutique en ligne/Firebase.

## Génération locale (Windows 10/11)

1. Installer Node.js LTS.
2. Ouvrir un terminal dans ce dossier.
3. Exécuter `npm install`.
4. Exécuter `npm start` pour tester.
5. Exécuter `npm run build` pour générer l'installateur et la version portable dans `dist`.

Le workflow GitHub Actions `Build Windows Desktop` génère aussi les fichiers .exe téléchargeables.
