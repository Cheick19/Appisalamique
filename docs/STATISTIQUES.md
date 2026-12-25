# Statistiques anonymes et avis

## Aujourd'hui

- L'accord est demandé une fois, avant tout comptage. Oui et Non ont la même forme. Sans accord, rien n'est écrit.
- Un résumé par semaine, sur le téléphone (`data/Usage.kt`). Seules la semaine en cours et la précédente sont gardées.
- **Aucun envoi n'existe dans le code.** La personne peut partager elle-même son résumé.
- Arrêter efface tout.
- « Votre avis » : la réponse n'est ni gardée ni envoyée. Elle part par l'application que la personne choisit.

| Champ | Valeur |
|---|---|
| Semaine | date du vendredi |
| Jours d'utilisation | 1 à 7 |
| Parties ouvertes | liste fixe `Part` |
| Semaine de participation | 1, 2 à 4, 5 à 12, 13 et plus |
| Leçons finies | 0, 1 à 5, 6 à 20, 21 et plus |
| Profil | choix fait à l'accueil |
| Pays | sans la ville |
| Version | de l'application |

Jamais : prières, jeûnes, textes lus ou récités, voix, position, nom, identifiant, « Comment allez-vous ? » (même son ouverture).

## Avant d'envoyer quoi que ce soit

1. Dire qui reçoit les données, où et combien de temps, dans une politique de confidentialité publiée et vérifiée par un juriste.
2. **Redemander l'accord** : l'écran actuel promet qu'aucun envoi n'a lieu sans cela. Le « oui » d'aujourd'hui ne suffit pas.
3. N'envoyer que la semaine terminée, une seule fois, en connexion chiffrée.
4. Côté serveur : ne pas enregistrer l'adresse IP avec le résumé, et ne pas afficher un groupe de moins de 10 personnes (un profil rare dans un petit pays peut désigner quelqu'un).
5. Remplir la déclaration de sécurité des données du Play Store et corriger les textes `about`, `usage_unsent` et le README.

## Limites connues

- On ne voit pas les personnes qui abandonnent pendant l'accueil, puisque l'accord vient après.
- Sans identifiant, on ne peut pas suivre une même personne d'une semaine à l'autre : la tranche de participation donne une idée du retour, pas un taux exact.
- Ceux qui acceptent ne représentent pas tout le monde.
