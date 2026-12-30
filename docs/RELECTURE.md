# Contenus religieux à faire relire

**Dossier à remettre au relecteur** : `python3 tools/dossier_relecture.py SORTIE` écrit deux PDF, le dossier complet (tous les textes de l'application, numérotés, avec cases à cocher) et les questions seules (`tools/questions.json`). Demande Node avec Playwright, et Python avec pypdf. Garder le PDF envoyé : les numéros changent quand des textes sont ajoutés.

Six ensembles : le programme quotidien, le guide de prière malikite, les invocations, le parcours « Apprendre l'islam », les 99 noms d'Allah et le Ramadan (plus bas).

**Aucun de ces contenus n'a encore été validé.** Les références Bukhari, Muslim, Tirmidhi et Abou Daoud du tableau ont été comparées à une base de hadiths (numérotation de sunnah.com) : chaque numéro correspond bien au sujet. Restent à vérifier : al-Hakim et al-Bayhaqi pour Al-Kahf, les renvois au Coran, et la pertinence de chaque usage.
Les textes affichés sont dans `app/src/main/res/values/strings.xml`, les règles d'affichage dans `domain/DailyProgram.kt`.

| Contenu | Référence indiquée | Affiché | Relu par / date |
|---|---|---|---|
| Jeûne du Ramadan | Coran 2:185 | Ramadan | |
| Prière de l'Aïd | Bukhari 956 | 1 chawwal, 10 dhou al-hijja | |
| Invocations du matin et du soir | Coran 33:41-42 | Tous les jours, sauf profil débutant | |
| Duha | Muslim 720 | Profil régulier | |
| Lavage du vendredi | Bukhari 877 | Vendredi | |
| Jeûne d'Arafat | Muslim 1162 | 9 dhou al-hijja | |
| Jeûne d'Achoura | Muslim 1162, 1134 | 9 et 10 mouharram | |
| Jours blancs | Tirmidhi 761 | 13, 14, 15 (jamais le 13 dhou al-hijja) | |
| Lundi et jeudi | Tirmidhi 747 | Lundi, jeudi | |
| Six jours de chawwal | Muslim 1164 | Tout chawwal après l'Aïd | |
| Sourate Al-Kahf | al-Hakim, al-Bayhaqi | Vendredi | |
| Prière sur le Prophète ﷺ | Abou Daoud 1047 | Vendredi | |
| Lecture du Coran | Coran 73:20 | Tous les jours | |
| Transmission aux enfants | Coran 66:6 | Profil parent | |
| Tarawih | Bukhari 37 | Ramadan | |
| Witr | Bukhari 998 | Tous les jours, sauf profil débutant | |
| Avant de dormir | Bukhari 2311, 5017 | Tous les jours | |
| « Les actes les plus aimés… » | Bukhari 6464 | Bas du programme (traduction à vérifier) | |

## Questions pour le relecteur

1. En école malikite, faut-il masquer les jours blancs et les six jours de chawwal, ou garder la mention de divergence ?
2. Le texte sur le rattrapage des prières délaissées volontairement est-il juste et suffisant ?
3. Le libellé « Dispensée » convient-il (règles, suites de couches) ?
4. Les méthodes de calcul par pays et la règle des nuits courtes conviennent-elles aux mosquées visées ?

5. Al-Akhdari écrit que celui qui a des prières à rattraper ne fait pas de surérogatoires (Duha et Tarawih compris), sauf Shaf', Witr, les deux rakaas du Fajr, les Aïds, l'éclipse et la demande de pluie. L'application propose Duha et Tarawih à tous : faut-il les masquer quand il reste des prières à rattraper ?

## Guide de prière malikite

Les étapes sont dans `app/src/main/assets/guide_malikite.json`, les textes arabes, phonétiques et traductions dans `textes.json`. Une fois relu, passer `"reviewed"` à `true` pour retirer l'avertissement.

Sources lues :

- [La Risala, arabe et anglais, éd. Joseph Kenny](https://dhspriory.org/kenny/RISALA.htm) (chapitres 2, 4, 10, 15)
- [Mukhtasar d'al-Akhdari, en arabe](https://shamela.ws/book/9548)
- [La Achmawiyya, traduction anglaise](https://www.muwatta.com/ebooks/english/matn_al-ashmawiyyah_en.pdf)
- Muwatta 203, Muslim 405 et 772, Tirmidhi 55

Relu par / date :

### Choix à valider

1. **Mains pendant la récitation** : bras le long du corps, en signalant que certains malikites les croisent. La phrase vient des connaissances générales : les passages lus ne tranchent pas.
2. **Qounout** : avant l'inclinaison (al-Akhdari, Achmawiyya), après étant permis (la Risala cite d'abord « après »). L'édition Kenny imprime « wa iyyâka nasʿâ » ; nous avons retenu « wa ilayka nasʿâ », comme la Achmawiyya.
3. **Hauteur des mains au takbir** : épaules (Risala) ou oreilles (al-Akhdari).
4. **Descente en prosternation** : mains avant les genoux (Achmawiyya, étapes illustrées).
5. **Index pendant le tachahhoud** : mouvement permis ; al-Akhdari le recommande, la Risala rapporte plusieurs avis.
6. **Entre les orteils** : présenté dans le lavage obligatoire des pieds (al-Akhdari) ; la Risala le dit facultatif.
7. **Basmala** : omise dans la prière obligatoire. Une note de la Achmawiyya signale un autre avis.
8. **Prière sur le Prophète ﷺ** : version de Muslim 405, plus courte que celle de la Risala.
9. **« Rabbi ghfir lî »** : la Achmawiyya le donne en transcription ; l'écriture arabe est de nous.
10. **Grand lavage** : le cas des saignements prolongés (istihada) n'est pas traité.
11. **Femmes** : posture resserrée et voix plus basse, selon la Risala 10.09.

### À vérifier aussi

- Les transcriptions phonétiques, et les traductions françaises hors Coran : elles ont été faites pour l'application.
- La vocalisation du qounout et du tachahhoud.
- La lecture affichée est celle de Hafs. Faut-il proposer Warsh ?
- La récitation d'Aaqib Azeez (Hafs) : personne ne l'a encore écoutée en entier pour l'application. Tajwid, erreurs éventuelles, et correspondance entre chaque fichier et sa sourate.
- La Fatiha enregistrée : si elle commence par la basmala, l'élève malikite doit savoir qu'il ne la dit pas dans la prière obligatoire (la note sous le texte l'indique).
- Le texte de l'onglet Coran vient de Tanzil. Ses 6 236 versets ont été comparés à ceux de QuranEnc : mêmes lettres partout, hors voyelles, alifs et hamzas, que les deux éditions codent différemment.
- Les dessins de chaque étape (`app/src/main/assets/dessins.json`), volontairement sans visage : montrent-ils les bons gestes, surtout l'essuyage de la tête, le lavage du pied jusqu'à la cheville, le tayammum, l'index et le salut vers la droite ?
- La traduction du Coran est celle de Rachid Maach (QuranEnc.com, v1.0.6), sans modification. Elle est plus explicative que celle de Hamidullah, utilisée jusqu'en 0.6.0 et réservée par Tanzil à un usage non commercial. Convient-elle ?

## Invocations du matin, du soir et du coucher

Ordre et répétitions dans `app/src/main/assets/invocations.json`, textes dans `textes.json`. Une fois relu, passer `"reviewed"` à `true`.

Les textes arabes ont été comparés, sans les voyelles, à une base de hadiths et à la Risala. Relu par / date :

| Moment | Texte | Fois | Source |
|---|---|---|---|
| Matin | Au réveil | 1 | Bukhari 6312 |
| Matin, soir | Al-Ikhlas, Al-Falaq, An-Nas | 3 | Abou Daoud 5082, Tirmidhi 3575 |
| Matin, soir | « Allâhumma bika nusbihu… » | 1 | Risala 43.05 |
| Matin, soir | « La royauté appartient à Allah » | 1 | Muslim 2723 |
| Matin, soir | La meilleure demande de pardon | 1 | Bukhari 6306 |
| Matin, soir | « Bismi llâhi lladhî lâ yadurru… » | 3 | Abou Daoud 5088, Tirmidhi 3388 |
| Matin, soir | « Allâhumma fâtira s-samâwâti… » | 1 | Abou Daoud 5067 |
| Matin, soir | Demander la préservation | 1 | Abou Daoud 5074 |
| Matin | « ʿAdada khalqih… » | 3 | Muslim 2726 |
| Soir | « Aʿûdhu bi-kalimâti llâh… » | 1 | Muwatta 1743, Muslim 2709 |
| Matin, soir | « Subhâna llâhi wa bi-hamdih » | 100 | Muslim 2692 |
| Coucher | Ayat al-Kursi | 1 | Bukhari 2311 |
| Coucher | Al-Baqara 285-286 | 1 | Bukhari 5009 |
| Coucher | Les trois sourates, dans les mains | 3 | Bukhari 5017 |
| Coucher | Subhâna llâh, al-hamdu lillâh, Allâhu akbar | 33, 33, 34 | Bukhari 5362 |
| Coucher | « Bismika rabbi wadaʿtu janbî… » | 1 | Bukhari 6320 |
| Coucher | « Allâhumma qinî ʿadhâbak… » | 1 | Abou Daoud 5045, Tirmidhi 3398 |
| Coucher | « Bismika llâhumma amûtu wa ahyâ » | 1 | Bukhari 6324 |
| Coucher | Al-Kafirun | 1 | Abou Daoud 5055 |
| Coucher | « Allâhumma aslamtu wajhî… » | 1 | Bukhari 6311 |

Questions pour le relecteur :

1. **« Bika nusbihu… »** : la fin suit la Risala (« an-nushûr » le matin, « al-masîr » le soir). Abou Daoud 5068 et Tirmidhi 3391 donnent d'autres variantes. Convient-il ?
2. **Version du matin de « La royauté… »** : Muslim ne détaille que celle du soir ; celle du matin vient de Hisn al-Muslim 77.
3. **« Radîtu billâhi rabban… »** : écartée, car la base classe Abou Daoud 5072 comme faible ; Tirmidhi 3389 en donne une version pour le soir. Faut-il l'ajouter ?
4. **« Allâhumma qinî… »** : dite une fois, car la base juge faible la mention « trois fois ».
5. **Ayat al-Kursi matin et soir** : proposée seulement au coucher. Faut-il l'ajouter ?
6. **Quand commence « le soir »** : après Asr ou après Maghrib ? L'application écrit « en fin de journée » et rappelle par défaut 30 min après Asr (au choix : 60 min après Asr, ou 20 min après Maghrib).
7. **Version courte** : le choix des textes est le nôtre. Convient-il à un débutant ?
8. **Ordre du coucher** : Al-Kafirun en avant-dernier, « Allâhumma aslamtu… » en dernier.

## Parcours « Apprendre l'islam »

Les 63 leçons et leurs quiz sont dans `app/src/main/assets/parcours.json`. Une fois relu, passer `"reviewed"` à `true` pour retirer l'avertissement. Les versets affichés viennent de l'onglet Coran ; les hadiths sont traduits ou résumés par nous.

Points à examiner en priorité :

1. **Connaissances générales sans référence précise** : quatre écoles, cinq catégories de règles, conditions du repentir, dates et récits de la Sira (naissance, Khadija, Hégire, Médine).
2. **Mariage** : le texte dit qu'on ne marie personne de force (Bukhari 5136). La Risala (32.01) donne au père un droit de contrainte dans certains cas : la formulation convient-elle ?
3. **Jeûne interrompu par oubli** : rattrapage malikite, avec mention de l'autre avis (Bukhari 1933).
4. **Zakat** : seuils convertis en grammes (85 g d'or, environ 600 g d'argent).
5. **Voyage** : quatre barids arrondis à « environ 80 km » ; séjour de quatre jours.
6. **Tenue** : visage et mains exceptés (Abou Daoud 4104) ; entre le nombril et les genoux pour l'homme (Abou Daoud 4114).
7. **Toucher le Coran** : état d'ablution demandé ; préciser le cas de l'élève et du téléphone ?
8. **Jésus** : élévation et retour avant la fin des temps (Coran 4:157-158, Bukhari 3448).
9. **Non-musulmans** : la Risala (43.01) déconseille de saluer le premier un juif ou un chrétien ; la leçon n'en parle pas.
10. **Santé et violence** : les leçons conseillent d'aller voir un médecin, et de se mettre à l'abri en cas de violence dans le couple.

## Les 99 noms d'Allah

Contenu : `app/src/main/assets/noms.json`. Une fois relu, passer `"reviewed"` à `true`.

- La liste et son ordre sont ceux de Tirmidhi 3507, version jugée faible ; l'application le dit. Faut-il garder cette liste ou en suivre une autre ?
- `"exact": true` : le verset ou le hadith cite le nom lui-même. `false` : il en porte seulement le sens (« Ce texte porte le sens du nom »).
- Les sens et les conseils « À vivre aujourd'hui » sont rédigés par nous.
- Certains savants demandent de citer ensemble les noms opposés (al-Mouʿizz et al-Moudhill, ad-Dârr et an-Nâfiʿ) : ajouter une remarque ?

## Ramadan, jeûne et zakat

Textes dans `strings.xml` (`ramadan_…`, `fast…`, `zakat_…`), calculs dans `domain/Ramadan.kt` et `domain/Zakat.kt`.

1. **Fin du souhour** : affichée à l'heure exacte du Fajr calculé, sans marge de prudence. Faut-il en ajouter une ?
2. **Retard de rattrapage** : la Risala (23.05) demande un moudd par jour quand le Ramadan suivant arrive. Le texte renvoie à l'imam en cas d'empêchement.
3. **Jour rompu exprès** : l'application renvoie à la leçon pour l'expiation.
4. **« Remplacé par un repas donné »** : proposé pour une incapacité durable (Coran 2:184, Risala 23.04).
5. **Seuil de la zakat sur l'argent** : 85 g d'or. Le seuil plus bas, sur l'argent-métal, est signalé.
6. **Or porté** : non compté en école malikite (Risala 25.08). Les autres écoles ne sont pas détaillées.
7. **Dettes** : enlevées seulement si les autres biens ne peuvent pas les couvrir (Risala 25.05).
8. **Zakat de fin de jeûne** : rappelée du 28 Ramadan au jour de l'Aïd (Bukhari 1503).
9. **Nuit du Destin** : proposée chaque soir à partir du 20 au soir (Bukhari 2020).
10. **Invocation de l'iftar** : Abou Daoud 2357 (jugé bon) ; celle du numéro 2358, jugée faible, n'est pas proposée.

## Mémorisation du Coran

1. **Découpe audio** : `assets/coran/versets.json` donne le début et la fin de chaque verset pour les 7 sourates fournies avec l'application (1, 97, 103, 108, 110, 112, 113). Relevés d'après les silences et contrôlés par la durée de chaque verset ; à écouter en entier par une personne qui connaît ces sourates.
2. **Autres sourates** (depuis 0.27.1) : l'écoute se limite aussi au verset à apprendre, avec les repères calculés par le téléphone, et l'écran le dit. Contrôle sur les vraies récitations des sourates 95, 102, 104, 106, 107, 111 et 114 : les 47 versets tombent chacun entre deux silences. À écouter, surtout dans les sourates longues, où un verset peut contenir des pauses.
3. **Révisions** : 1, 3, 7, 14 puis 30 jours. C'est une aide pour la mémoire, présentée comme telle.
4. **Hadiths cités** : Bukhari 5027, 5033 et 4937.

## Hajj et Omra

Contenu dans `assets/guide_hajj.json`, trois invocations dans `textes.json` (`rabbana_atina`, `safa_dhikr`, `retour`).

1. **Tamattou, qiran, ifrad** : l'ifrad est présenté comme préféré chez les malikites (Risala 28.16).
2. **Miqat en avion** : le texte dit de mettre la tenue avant et de faire l'intention à l'annonce. Le cas des vols vers Djeddah est renvoyé au guide.
3. **Lavage de l'ihram** : présenté sans rang ; la traduction anglaise de la Risala dit « required ».
4. **Interdits** : liste de la Risala 28.15. Parapluie, montre, lunettes et savon parfumé sont des précisions pratiques sans source citée.
5. **Fin de la talbiya** : à Arafat selon la Risala (28.07) ; l'autre avis (Bukhari 1685) est signalé.
6. **Après les cailloux et la coupe du 10** : le parfum est évité jusqu'aux tours, présenté comme l'avis malikite ; source malikite à ajouter (Bukhari 1754 rapporte le contraire).
7. **Second passage à Safa et Marwa** : pour le tamattou (Bukhari 1572).
8. **Femmes** : règles, tenue, marche sans courir (pas de source citée), voyage sans proche parent (avis partagés).
9. **Heures des cailloux** les 11, 12 et 13 : après dhouhr (Risala 28.11).
10. **Médine** : salutation au Prophète ﷺ, sans invocation adressée à lui.
11. **Dessins** : silhouettes sans visage ; le sens des tours laisse la Kaaba à gauche.

## Surlignage pendant l'écoute

Pour les 7 sourates fournies, les repères ont été contrôlés. Pour les sourates téléchargées, le téléphone les calcule (`audio/VerseAligner.kt`) : ils sont approchés, et l'écran le dit. Dans un essai simulé avec de longs versets coupés de pauses, environ 4 % des versets étaient mal placés. À écouter sur de vraies sourates longues.

## Récitation au micro

`audio/WordMatcher.kt` compare les mots écrits par le service vocal du téléphone aux mots du verset. Ce n'est pas un contrôle de la prononciation : voyelles brèves, allongements et tajwid n'y apparaissent pas, et le service peut deviner un verset connu malgré une faute. Mesure faite avec le texte simple de Tanzil : les 2 485 mots de la Fatiha et des sourates 78 à 114 sont retrouvés malgré la différence d'orthographe. À essayer avec de vraies voix, d'hommes, de femmes et d'enfants.

Sourate entière (`audio/Recital.kt`) : l'écoute reprend après chaque pause et suit la place dans la sourate. Mesure simulée sur les mêmes sourates : 8 mots justes sur 14 022 marqués faux à tort, environ 9 mots faux sur 10 repérés. Les versets qui se répètent (sourates 82, 109...) sont les plus délicats. Cette mesure ne tient pas compte des erreurs d'écoute du téléphone.

## Chemin du jour

Pratiques du jour dans `assets/pratiques.json` (28, une par jour). Points à vérifier : résumé fidèle de chaque hadith ; « Deux rakaas en entrant à la mosquée » et la Douha selon l'usage malikite ; « Répondre à l'adhan » demande de répéter les paroles, sans détailler « hayya ʿala ». Les hadiths ont été relus en traduction anglaise.

## Bilan de la semaine

Le bilan cite Coran 59:18 (texte et traduction de l'onglet Coran). À vérifier : le choix du verset, et l'objectif « Prier N prières à l'heure », présenté comme un palier avec le rappel que les cinq prières restent obligatoires.

## Comment allez-vous ?

Contenu dans `assets/coeur.json` : douze états, chacun avec un verset, un hadith, une invocation et un acte. Trois invocations sont nouvelles dans `textes.json` : `taawwudh`, `istirja`, `douleur`. Les hadiths sont traduits ou résumés par nous, d'après l'arabe. À vérifier :

- Le lien entre chaque état et son verset est-il juste, sans sortir le verset de son sens ? Une phrase dit qui parle quand c'est nécessaire (93:3-5, 12:87, 26:78-80, 3:134).
- Les invocations de « solitude », « éloigné » et « envie » sont rapportées ou coraniques, mais pas prescrites pour ces états précis. Faut-il le dire ?
- Deux hadiths servent un sens voisin : l'acte utile (Muslim 2664) et la subsistance (Tirmidhi 2344). Conviennent-ils ?

## Widget

Un verset par jour, parmi 28 versets courts dont la liste est dans `widget/WidgetVerse.kt`. Le texte de Tanzil et la traduction sont montrés en entier ou pas du tout. À vérifier : ces versets se comprennent-ils bien seuls, sans leur contexte ?

## Mon jardin

Un dessin qui se remplit avec les actes notés. Il est dit à l'écran qu'il ne mesure ni la foi ni la récompense et ne représente pas le Paradis. À vérifier : ce principe et cette phrase conviennent-ils ?

## Tasbih

Contenu dans `assets/tasbih.json`, textes dans `textes.json`. L'arabe a été comparé, sans les voyelles, à une base de hadiths et au Coran.

La demande de pardon a sa scène : une silhouette sans visage porte un sac qui s'allège, puis lève les mains. Rien n'est écrit sur le sac et une note dit qu'il ne compte pas les péchés (Tirmidhi 3540, traduit par nous). Cette image convient-elle ?

Deux autres scènes suivent un hadith : l'écume de la mer qui se retire (Bukhari 6405) et une balance de marché qui penche sous des perles de lumière (Bukhari 6406). Une note dit que la balance ne représente pas celle du Jour dernier. Conviennent-elles, ou faut-il retirer la balance ?

Depuis la version 0.27.0, sept autres scènes couvrent tous les zikr dits au moins dix fois. Une note explique chaque image dans « Mérite et réglages ». À vérifier : le lien avec le texte, et le rangement de chaque zikr (liste `Story` dans `data/Tasbih.kt`).

| Scène | Appui | Zikr |
|---|---|---|
| Ciel qui s'emplit de lumières | Muslim 223 | Subhâna llâh, prière sur le Prophète ﷺ |
| Arbre qui pousse | Coran 14:24-25 | Lâ ilâha illa llâh, tahlil, prière, parents et enfants |
| Pluie sur la terre sèche | Coran 42:28 | miséricorde, subsistance, bienfaits, repentir d'Adam |
| Barque vide, tempête qui se calme | Coran 21:87-88 | détresse, protection |
| Lanternes et livre ouvert | simple image | science, guidée, cœur |
| Montagne gravie pas à pas | Bukhari 2993 et 6384 | Allâhu akbar, Lâ hawla, fermeté |
| Lever du soleil | Muslim 2695 | quatre paroles, bien ici-bas et dans l'au-delà, « ouvre ma poitrine » |

Points délicats : la barque ne raconte pas l'histoire de Younous ; l'arbre n'est pas un arbre du Paradis ; les lanternes ne représentent pas la lumière d'Allah ; le nombre de lumières n'est pas celui des récompenses. Les scènes avec une silhouette ne servent jamais aux paroles d'un prophète rapportées par le Coran, pour que personne ne croie le voir. Est-ce suffisant ?

1. **Après la prière** : trois demandes de pardon et « Allâhumma anta s-salâm… » (Muslim 591), puis 33, 33, 33 et le tahlil (Muslim 597).
2. **Demande de pardon** : le nombre cent vient de Muslim 2702, la formule de Bukhari 6307.
3. **Nombre libre** : 33 est proposé au départ sans être présenté comme une sunna.
4. **« Subhâna llâhi l-ʿazîmi wa bi-hamdih »** (Tirmidhi 3464) : écarté, la version consultée est jugée faible.

### Ajouts de la version 0.18.0

- 38 textes : 21 invocations du Coran, copiées du texte de l'application (seule la chadda de liaison du premier mot est retirée quand on commence par lui), et 17 invocations de hadiths, comparées à la base sans les voyelles.
- Le nombre 10 proposé pour les invocations est un réglage de départ : l'application dit qu'aucun nombre n'est fixé.
- « Allâhumma ajirnî mina n-nâr » sept fois (Abou Daoud 5079) : écarté, jugé faible. À la place : demander le Paradis et la protection du Feu trois fois (Tirmidhi 2572).
- « Le wird du jour » réunit trois zikr rapportés cent fois ; leur réunion est présentée comme une proposition de l'application.
- « Mon wird » est composé par l'utilisateur, sans avis de l'application sur son contenu.

## Adhan

Enregistrement `res/raw/adhan.mp3` (Aaqib Azeez, CC0), douze phrases comptées sur le signal, non écouté par une personne. À vérifier :

1. la récitation et la prononciation, par une écoute complète ;
2. la forme : quatre takbirs au début, alors que l'usage malikite en dit deux et répète les deux attestations ;
3. le Fajr : la phrase « as-salâtu khayrun mina n-nawm » manque, l'application le dit dans les réglages.

## Apprendre les invocations

1. **La voix** : faute d'enregistrements libres vérifiés, les invocations hors Coran sont lues par la voix arabe du téléphone, annoncée comme automatique. Le Coran ne passe jamais par elle. À dire : est-ce acceptable pour des invocations, en attendant un récitateur ? La qualité change d'un téléphone à l'autre ; elle n'a pas été écoutée.
2. **L'arrêt** : avant une ponctuation, la dernière voyelle n'est pas prononcée (« qadîr »). C'est `Speech.spokenForm` ; le texte affiché ne change pas.
3. **Le découpage** : 55 textes sont coupés en morceaux (`parts` dans `textes.json`, produit par `tools/morceaux.py`, `--voir` pour les lire). Vérifier qu'aucune coupure ne trompe sur le sens, surtout dans les versets longs.
