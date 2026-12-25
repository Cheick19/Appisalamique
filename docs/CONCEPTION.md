# Conception

L'application répond chaque jour à deux questions : **que dois-je faire maintenant ?** et **quelle est ma prochaine étape ?**

## Principes

- Chaque contenu religieux cite sa source et est relu par une personne qualifiée avant publication.
- Les différences entre écoles sont signalées avec respect.
- Pas de fatwa : les cas personnels sont renvoyés vers un imam ou une personne de science.
- Pas de publicité, pas de compte, données sur le téléphone, fonctionnement hors ligne. Seule exception : la récitation au micro passe par le service vocal du téléphone, qui peut utiliser internet ; l'application le dit et demande l'accord avant.
- Statistiques d'utilisation : seulement avec accord, sans identifiant, visibles et effaçables. Voir [STATISTIQUES.md](STATISTIQUES.md).
- Le suivi encourage la régularité, sans classement ni reproche.

## Étapes

1. **Pratique quotidienne** (faite, 0.1) : Aujourd'hui, horaires, adhan, Qibla, suivi
2. **Prier** : guide pas à pas des ablutions et de la prière (école malikite : fait en 0.2.0, à relire), invocations du matin, du soir et du coucher (fait en 0.3.0, à relire ; rappels en 0.4.0)
3. **Coran** : lecture arabe et audio (fait en 0.6.0 ; récitation à faire écouter), traduction (fait en 0.7.0) ; reste : phonétique, lecture de Warsh, sourates 28 et 89 en audio
4. **Apprendre** : parcours de 63 leçons avec quiz (fait en 0.8.0) et 99 noms d'Allah (fait en 0.9.0) ; à faire relire
5. **Approfondir** : mode Ramadan et zakat (fait en 0.10.0, à relire) ; mémorisation (fait en 0.11.0, découpe des versets à faire écouter)
6. **Accompagner** : chemin du jour (fait en 0.15.0, pratiques à relire), bilan de la semaine et objectif (fait en 0.16.0)
7. **Élargir** : Hajj et Omra (fait en 0.12.0, à relire) ; reste : espace famille, autres langues

## Choix par défaut, à confirmer

- Public : francophones débutants ou qui reprennent la pratique
- École proposée en premier : malikite ; les quatre écoles sont disponibles

## Code

- `domain/` : calculs purs (horaires, date hégirienne, programme du jour)
- `data/` : réglages (DataStore) et journal (Room)
- `alarm/` : programmation des alarmes, notifications, lecture de l'adhan
- `audio/` : lecteur (Media3) et téléchargement des récitations
- `ui/` : écrans Compose

La journée de culte va du Fajr au Fajr suivant : le Isha peut donc être noté après minuit.
