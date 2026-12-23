# Rafiq

Compagnon quotidien du musulman, pour Android. « Rafiq » (compagnon) est un nom provisoire.

- **Aujourd'hui** : prochaine prière, suivi des cinq prières, programme du jour adapté au profil et au calendrier hégirien
- **Prière** : horaires pour tous les jours, dernier tiers de la nuit
- **Apprendre à prier** : ablutions, grand lavage, tayammum, prière pas à pas, textes en arabe, oublis (école malikite), avec un dessin à chaque étape
- **Invocations** : matin, soir et coucher, avec compteur, version courte ou complète
- **Suivi** : sept derniers jours, régularité sur 30 jours, prières à rattraper
- **Qibla** : boussole corrigée de la déclinaison magnétique
- **Notifications** : réglables prière par prière, avec un fichier d'adhan choisi par l'utilisateur ; rappels pour les invocations

L'application n'a pas la permission internet : rien ne quitte le téléphone.

## Construire

JDK 17 ou plus, SDK Android 36.

```
./gradlew :app:assembleDebug        # app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:testDebugUnitTest    # tests ; captures d'écran dans app/build/screens
```

## Documents

- [Conception et étapes](docs/CONCEPTION.md)
- [Contenus religieux à faire relire](docs/RELECTURE.md)

Police arabe : Amiri Quran ([licence OFL](docs/LICENCE-Amiri-Quran.txt)). Texte coranique : QuranEnc.com, via quran-json (CC BY-SA 4.0). Traduction : Muhammad Hamidullah.

Calcul des horaires : [adhan-java](https://github.com/batoulapps/adhan-java) (licence MIT).
