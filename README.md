# Rafiq

Compagnon quotidien du musulman, pour Android. « Rafiq » (compagnon) est un nom provisoire.

- **Aujourd'hui** : prochaine prière, suivi des cinq prières, programme du jour adapté au profil et au calendrier hégirien
- **Prière** : horaires pour tous les jours, dernier tiers de la nuit
- **Apprendre l'islam** : 63 leçons illustrées en 9 modules (foi, piliers, vie du Prophète ﷺ, autres prophètes, caractère, relations, vie quotidienne, progression), chacune avec un quiz
- **Les noms d'Allah** : les 99 noms avec leur sens, un verset ou un hadith et un conseil ; un nom du jour
- **Apprendre à prier** : ablutions, grand lavage, tayammum, prière pas à pas, textes en arabe, oublis (école malikite), avec un dessin à chaque étape
- **Invocations** : matin, soir et coucher, avec compteur, version courte ou complète
- **Apprendre les invocations** : écouter, répéter, cacher, réciter au micro morceau par morceau, puis réviser ; voix arabe du téléphone pour les invocations, récitateur pour les versets
- **Coran** : les 114 sourates en arabe avec leur traduction française et ses notes, reprise de la lecture, écoute avec lecture en boucle (112 sourates ; six courtes et la Fatiha sont incluses, les autres se téléchargent)
- **Ramadan et jeûne** : souhour et iftar, réveil du souhour, jours jeûnés et à rattraper, plan de lecture du Coran, calcul de la zakat
- **Mémoriser le Coran** : verset par verset, texte à cacher, récitation enchaînée, révisions espacées (1, 3, 7, 14 puis 30 jours)
- **Mon chemin du jour** : sur l'accueil et en notification, une sourate, une leçon et une pratique, selon l'avancée
- **Bilan de la semaine** : chaque vendredi, ce qui a été prié et appris, et un objectif simple pour la suite
- **Comment allez-vous ?** : douze états du cœur, chacun avec un verset, une parole du Prophète ﷺ, une invocation à écouter et un petit acte ; le choix n'est pas enregistré
- **Widget** pour l'écran d'accueil du téléphone : prochaine prière et temps restant, horaires, verset du jour, prochaine étape
- **Mon jardin** : un paysage qui pousse avec les prières, les invocations, le Coran, les leçons, les bonnes actions et le jeûne ; rien n'y fane pendant une absence
- **Tasbih** : compteur de zikr, chapelet animé, scènes animées liées au sens (dix scènes : sac qui s'allège, mer, balance, ciel étoilé, arbre, pluie, tempête qui se calme, lanternes, montagne, lever du soleil), 55 zikr et invocations avec leur source, wird personnel
- **Hajj et Omra** : guide pas à pas avec dessins, compteur de tours, de trajets et de cailloux
- **Récitation au micro** : dans la mémorisation, verset par verset ou sourate entière à texte caché, les mots reconnus et ceux à reprendre, ou s'enregistrer et se réécouter
- **Lecture suivie** : le verset récité ou touché est surligné, vitesse de ×0,5 à ×2
- **Suivi** : sept derniers jours, régularité sur 30 jours, prières à rattraper
- **Qibla** : boussole corrigée de la déclinaison magnétique
- **Notifications** : réglables prière par prière, avec l'adhan en entier (fourni, ou un fichier de l'utilisateur) ; rappels pour les invocations

Internet ne sert qu'à télécharger, depuis Wikimedia Commons, les récitations demandées par l'utilisateur. Le suivi et la position restent sur le téléphone. Les statistiques anonymes sont facultatives et ne sont pas envoyées : voir [docs/STATISTIQUES.md](docs/STATISTIQUES.md).

## Construire

JDK 17 ou plus, SDK Android 36.

```
./gradlew :app:assembleDebug        # app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:testDebugUnitTest    # tests ; captures d'écran dans app/build/screens
```

## Documents

- [Conception et étapes](docs/CONCEPTION.md)
- [Contenus religieux à faire relire](docs/RELECTURE.md)

Police arabe : Amiri Quran ([licence OFL](docs/LICENCE-Amiri-Quran.txt)).

Coran :

- Onglet Coran : [Tanzil Project](https://tanzil.net), texte Uthmani 1.1 (CC BY 3.0, modification interdite), dans `app/src/main/assets/coran/texte.txt`
- Traduction et notes : Rachid Maach, [QuranEnc.com](https://quranenc.com/fr/browse/french_rashid), v1.0.6. Conditions : ne rien modifier, citer la source et la version, suivre les mises à jour, pas de publicité inappropriée. À vérifier avant chaque version de l'application.
- Noms des sourates en français : quran-json (CC BY-SA 4.0)
- Extraits du guide et des invocations : QuranEnc.com, via quran-json (CC BY-SA 4.0)
- Récitation : [Aaqib Azeez](https://commons.wikimedia.org/wiki/Category:Recitations_of_the_Qur'an_by_Aaqib_Azeez), Wikimedia Commons (CC0), Hafs. Les fichiers inclus sont convertis en Opus mono 48 kbit/s.

Adhan : Aaqib Azeez, [Wikimedia Commons](https://commons.wikimedia.org/wiki/File:The_Adhan_-_Muslim_Call_to_Prayer_-_Aaqib_Azeez.mp3) (CC0).

Calcul des horaires : [adhan-java](https://github.com/batoulapps/adhan-java) (licence MIT).
