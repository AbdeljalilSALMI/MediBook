# Sprint 1 · Parcours patient

| Ticket | En tant que patient, je souhaite… | Critères d’acceptation |
|---|---|---|
| MB-7 / US01 | créer mon compte | Prénom, nom, téléphone, e-mail et mot de passe obligatoires. Confirmation côté navigateur. Minimum 8 caractères. Réponse 201 et redirection avec message de succès. Doublon sans distinction de casse en 409. Données invalides en 400. PATIENT imposé, empreinte BCrypt et création atomique. |
| MB-8 / US02 | me connecter | Identifiants invalides, compte désactivé ou compte sans rôle en 401. JWT signé de 30 minutes, uniquement en mémoire. La connexion renvoie les rôles du compte et ouvre l’espace du rôle : mes rendez-vous, disponibilités, secrétariat ou administration. Chaque page et chaque route d’API reste fermée aux autres rôles. Mon compte protégé, déconnexion et perte de session au rechargement. |
| MB-9 / US03 | consulter les médecins | Liste publique paginée, médecins actifs uniquement. Portrait, spécialité, ville, expérience et prix en MAD. Chargement, erreur et liste vide visibles. |
| MB-10 / US04 | filtrer les résultats | Spécialités actives chargées depuis l’API. Recherche partielle du nom sans distinction de casse, combinable avec la spécialité. Retour à la première page et remise à zéro. |
| MB-11 / US05 | consulter un profil | Lien dynamique, coordonnées professionnelles, biographie et informations de la carte. Retour à la liste filtrée. Profil absent ou inactif en 404. |
| MB-28 | disposer du schéma complet | Onze migrations, 14 tables métier et entités, référentiel des rôles, contraintes d’intégrité et exclusions médecin et patient. |

## Vérifications

Exécuter Maven verify et la collection Postman dans l’ordre sur une base de développement avec les données de démonstration. Pour les règles de concurrence, exécuter verify.sql. Vérifier manuellement le refus d’une confirmation différente et la disparition de la session après rechargement.

Les US06 à US21 reposent sur le schéma. La réservation, le planning et l’administration sont aussi implémentés dans le code ; l’envoi de notifications reste hors périmètre.
