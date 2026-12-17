<p align="center"><img src="src/main/resources/static/images/logo-kw.svg" width="96" alt="Logo K&W"></p>

# KOUL & WAKEL

Application web de gestion du restaurant KOUL & WAKEL (Tunis), réalisée avec Spring Boot :
site public avec commande et réservation en ligne, espace client, espace livreur, espace de gestion
pour le personnel et l'administrateur, et API REST documentée.

## Sommaire

1. [Présentation](#1-présentation)
2. [Fonctionnalités](#2-fonctionnalités)
3. [Technologies](#3-technologies)
4. [Architecture](#4-architecture)
5. [Modèle de données](#5-modèle-de-données)
6. [Prérequis](#6-prérequis)
7. [Configuration MySQL](#7-configuration-mysql)
8. [Configuration `application.properties`](#8-configuration-applicationproperties)
9. [Installation](#9-installation)
10. [Lancement](#10-lancement)
11. [Comptes de démonstration](#11-comptes-de-démonstration)
12. [Documentation Swagger et API REST](#12-documentation-swagger-et-api-rest)
13. [Captures d'écran](#13-captures-décran)

Compléments : [Sécurité](#sécurité) · [Tests](#tests) · [Collection Postman](#collection-postman) ·
[Validation finale](#validation-finale) · [Limites connues](#limites-connues)

---

## 1. Présentation

KOUL & WAKEL couvre le fonctionnement complet d'un restaurant qui sert sur place, à emporter et en livraison :

- **les clients** consultent la carte, commandent en ligne, réservent une table, suivent leurs commandes et réservations ;
- **le personnel** (rôle STAFF) traite les commandes de la cuisine à la livraison, gère les réservations, les tables,
  les livreurs, le stock d'ingrédients et les messages reçus ;
- **les livreurs** voient les courses qui leur sont affectées et les font avancer depuis leur téléphone ;
- **l'administrateur** gère en plus la carte, les recettes, les comptes utilisateurs et consulte les statistiques de ventes.

Toutes les données (chiffres d'affaires, plats les plus vendus, stock, disponibilités…) sont lues et calculées en base
MySQL. Trois interfaces partagent les mêmes services métier : le site (Thymeleaf), l'espace de gestion `/admin`
et l'API REST `/api/**` (Swagger, Postman, appels JavaScript des pages).

## 2. Fonctionnalités

| Module | Ce que l'application permet |
|---|---|
| Carte | catégories et plats (photo, prix, temps de préparation, disponibilité, mis en avant), recherche multicritère, recette de chaque plat (ingrédients et quantité par portion) |
| Tables et réservations | tables (capacité, zone, état), tables libres pour un créneau, réservation en ligne avec attribution automatique de la plus petite table adaptée, créneaux de 2 h sans chevauchement, confirmation, annulation, suivi par référence + email |
| Commandes | sur place, à emporter, livraison ; numéro du jour `CMD-AAMMJJ-NNN`, prix figés, cycle de vie contrôlé, saisie au comptoir ou au téléphone, commande en ligne par le client |
| Livraisons | affectation à un livreur disponible, départ, livraison effectuée (commande payée), échec avec motif, disponibilité des livreurs, historique des courses |
| Stock | déduction automatique des ingrédients à la confirmation d'une commande, réintégration à l'annulation, entrées et sorties manuelles, seuils d'alerte, valeur du stock, historique des mouvements |
| Statistiques | CA du jour / du mois / d'une période et son évolution, ventes par jour, mois, année, heure, type de commande, plats et catégories les plus vendus, meilleurs clients, activité des livreurs, consommation d'ingrédients |
| Comptes et sécurité | inscription, connexion par identifiant ou email, 4 rôles, profil, mot de passe, gestion des comptes par l'administrateur, données client et livreur cloisonnées |
| Contact | formulaire du site enregistré en base, messages à traiter dans l'espace de gestion |

### Site public et espace client

Pages Thymeleaf + Bootstrap 5, données lues en base, responsive (navigation repliée sous 1200 px).

| Page | Adresse | Contenu |
|---|---|---|
| Accueil | `/` | présentation et chiffres réels (plats, couverts, commandes servies), catégories, spécialités du chef, plats les plus vendus (30 jours), horaires et coordonnées |
| Notre menu | `/menu` | carte rangée par catégorie (entrées, plats, pizzas & pâtes, burgers, desserts, boissons), recherche, filtre par catégorie, plats disponibles seulement, 5 tris (résultats paginés par 12), ajout au panier |
| Fiche plat | `/menu/{id}` | photo, description, prix, temps de préparation, disponibilité, quantité, plats de la même catégorie |
| Panier | `/panier` | quantités, suppression, vidage (avec confirmation), sous-total, temps de préparation estimé |
| Validation | `/commande` | sur place (choix d'une table libre), à emporter, livraison (nom, téléphone, adresse, instructions), remarques ; paiement **simulé** |
| Réservation | `/reservation` | date, heure, personnes, tables libres en direct, attribution automatique ou choix de la table, commentaire |
| Suivi de réservation | `/reservation/suivi` | référence + email (formulaire POST : l'email n'apparaît pas dans l'URL), annulation |
| Livraison, À propos, Contact | `/livraison`, `/a-propos`, `/contact` | conditions, zone, frais ; présentation du restaurant (tables et couverts calculés en base) ; formulaire enregistré en base |
| Espace client | `/compte`, `/compte/commandes`, `/compte/reservations` | coordonnées modifiables, historique paginé, suivi d'une commande (frise d'étapes actualisée toutes les 20 s), annulations |

Règles appliquées :
- **Panier** en session : il survit à la connexion ; les prix et la disponibilité sont relus en base à chaque
  affichage ; 20 portions maximum par plat ; un plat devenu indisponible bloque la validation jusqu'à son retrait.
- **Commande en ligne** réservée aux comptes clients : un visiteur est envoyé vers la connexion puis ramené à la
  validation ; le personnel et les livreurs voient un message (les commandes du personnel se saisissent dans l'espace
  de gestion). Sur place : seules les tables libres (ou celle où le client est déjà installé) sont acceptées.
  Livraison : frais ajoutés au total (`app.delivery.fee`). Annulation en ligne tant que la commande est en attente.
- **Réservation** : créneau de 2 h, chevauchement sur la même table refusé, annulation en ligne jusqu'à 2 h avant ;
  un client connecté réserve toujours à son nom.
- **Amélioration progressive** : tous les formulaires fonctionnent sans JavaScript ; `static/js/app.js` ajoute
  l'ajout au panier sans rechargement (requêtes `X-Requested-With` → réponse JSON), la mise à jour du panier,
  les fenêtres de confirmation, l'affichage selon le type de commande et la vérification des tables libres
  (`/api/tables/available`).

### Espace livreur

Le compte livreur arrive sur `/compte`, pensé pour le téléphone (les courses s'affichent en premier) :

- **ses livraisons en cours** : commande, heure, destinataire, adresse, téléphone cliquable, consignes, montant à
  encaisser (paiement à la livraison) ;
- **« Je pars »** quand la cuisine a terminé (commande prête ; sinon « En cuisine, pas encore prête ») ;
- **« Livrée »** : la commande passe livrée et payée, le livreur redevient disponible ;
- **« Problème »** pendant la course : motif (client absent, adresse introuvable…), la livraison est déclarée en
  échec et la commande annulée ;
- **disponibilité** : « Me mettre en pause » / « Je suis disponible » (refusé tant qu'une course est en cours) ;
- historique récent de ses courses.

Chaque bouton est un formulaire `POST /livreur/...` protégé par CSRF ; le livreur n'agit que sur les livraisons qui
lui sont affectées (sinon message d'erreur, rien n'est modifié).

### Espace de gestion (`/admin`)

Réservé au personnel (STAFF) et à l'administrateur (ADMIN) : après connexion, ils arrivent directement sur le tableau
de bord. Menu latéral avec compteurs (commandes à traiter, réservations du jour, livraisons à affecter, stock sous le
seuil, messages non traités), replié en panneau coulissant sur mobile. Graphiques : Chart.js 4.

| Rubrique | Adresse | Contenu et actions |
|---|---|---|
| Tableau de bord | `/admin` | 8 indicateurs (CA du jour, CA du mois et son évolution par rapport au mois précédent, commandes en cours, réservations du jour, panier moyen, clients, ingrédients à commander, valeur du stock), CA des 30 derniers jours et des 12 derniers mois, plats les plus vendus, stock à surveiller, commandes à confirmer, réservations du jour, dernières commandes |
| Commandes | `/admin/commandes`, `/historique`, `/{id}`, `/nouvelle` | file des commandes en cours (actualisée toutes les 15 s si quelque chose change, sans perdre une saisie en cours), historique avec recherche et filtres (statut, type, période), fiche avec frise d'étapes et bouton de l'étape suivante, annulation, affectation du livreur, saisie d'une commande au comptoir ou au téléphone (client existant ou nouveau, sur place / à emporter / livraison) |
| Réservations | `/admin/reservations` | onglets Aujourd'hui / Demain / À venir / Toutes, recherche et période, confirmer / terminer / annuler, création (pré-remplie depuis une fiche client) et modification avec contrôle des chevauchements |
| Tables | `/admin/tables` | tables et couverts en service, filtre et changement d'état (libre, occupée, réservée, hors service), tables libres pour un créneau avec passage direct à la réservation, CRUD (ADMIN) |
| Livraisons | `/admin/livraisons` | onglets À affecter / Assignées / En route / Livrées / Échecs, filtre par livreur, affectation à un livreur disponible, départ (commande prête), livrée, échec avec motif (la commande est annulée) |
| Plats, catégories | `/admin/carte/plats`, `/admin/carte/categories` | recherche et filtres, disponibilité en un clic, CRUD avec photo (ADMIN), recette (ingrédients et quantité par portion), suppression d'une catégorie avec déplacement de ses plats |
| Stock | `/admin/stock`, `/mouvements` | ingrédients avec seuil d'alerte et valeur, onglet « Sous le seuil », entrée / sortie manuelle (sortie refusée si le stock est insuffisant), historique filtrable des mouvements avec lien vers la commande |
| Livreurs | `/admin/livreurs` | liste, disponibilité, fiche avec coordonnées et historique paginé des courses, CRUD (ADMIN, suppression refusée s'il a un historique) |
| Clients | `/admin/clients` | recherche, fiche avec réservations et commandes, raccourcis « Réserver » et « Nouvelle commande », CRUD |
| Messages | `/admin/messages` | messages du formulaire de contact : À traiter / Traités, réponse par email (objet pré-rempli), marquer traité |
| Statistiques (ADMIN) | `/admin/statistiques` | période libre ou raccourcis (7 jours, 30 jours, mois, année…), CA par jour ou par mois, par heure, par type, par catégorie, par année, plats les plus vendus, commandes par statut, meilleurs clients, livreurs, consommation d'ingrédients ; chaque graphique a son tableau de valeurs |
| Comptes (ADMIN) | `/admin/utilisateurs` | recherche, création, rôles, rattachement à une fiche client ou livreur, activation, nouveau mot de passe, suppression |

Fonctionnement commun :
- chaque action est un formulaire `POST` protégé par CSRF, suivi d'une redirection et d'un message de confirmation
  ou d'erreur (le message métier du service : stock insuffisant, livreur indisponible, étape impossible…) ;
- les boutons réservés à l'administrateur ne sont pas affichés au personnel, et les routes correspondantes sont
  protégées côté serveur (`@PreAuthorize`) : un accès direct renvoie la page 403 ;
- suppressions et annulations demandent une confirmation ; le retour après action ramène à la page d'origine
  (adresse interne uniquement, jamais une adresse externe) ;
- listes paginées (15 lignes), requêtes avec `@EntityGraph` pour éviter les requêtes en cascade (N+1).

### Règles métier principales

- **Cycle de vie d'une commande** : `EN_ATTENTE → CONFIRMEE → EN_PREPARATION → PRETE → (EN_LIVRAISON) → LIVREE`,
  annulation possible jusqu'à `PRETE`. Toute autre transition est refusée (`409`).
- **Stock** : les ingrédients de la recette sont déduits à la **confirmation**, une seule fois (`stockDeducted`),
  dans la même transaction ; si un ingrédient manque, rien n'est déduit et le message indique le manque.
  Une annulation les réintègre. Un échec de livraison ne les réintègre pas (plats déjà préparés).
- **Réservations** : créneaux de 2 h entre 11:00 et 22:00 ; deux réservations actives d'une même table ne peuvent pas
  se chevaucher ; sans table choisie, la plus petite table libre adaptée est attribuée ; le client peut annuler
  en ligne jusqu'à 2 h avant.
- **Livraisons** : un livreur doit être actif et disponible pour être affecté ; il redevient disponible quand
  sa course est terminée. Le départ exige une commande prête.
- **Historique protégé** : un plat déjà commandé, une table, un client ou un livreur ayant un historique
  ne peuvent pas être supprimés (le message d'erreur propose l'alternative : indisponible, hors service, inactif).

## 3. Technologies

| Couche | Choix |
|---|---|
| Langage | Java 17 (compilé avec `--release 17`, fonctionne aussi sur un JDK plus récent) |
| Framework | Spring Boot 4.1.3 : Web MVC, Data JPA, Validation, Security, Thymeleaf |
| Persistance | Hibernate 7, MySQL 8+ (ou MariaDB 10.6+ avec le profil `mariadb`) |
| Interface | Thymeleaf 3.1, Bootstrap 5.3.3, Font Awesome 6, Chart.js 4, JavaScript sans framework |
| Documentation API | springdoc-openapi 3 (Swagger UI) |
| Outils | Lombok, Maven (wrapper `mvnw` inclus, aucune installation nécessaire) |
| Tests | JUnit 5, Mockito, AssertJ, Spring Boot Test (MockMvc, `@DataJpaTest`), Spring Security Test, H2 en mode MySQL |

## 4. Architecture

Architecture en couches : **contrôleur → service → repository → base**. Les contrôleurs ne contiennent aucune règle
métier ; les services portent les transactions et les règles ; les entités ne sortent jamais de la couche service
(les contrôleurs reçoivent et renvoient des DTO validés).

```
src/main/java/com/koulwakel/restaurant
├── entity            Entités JPA (+ enums/ : statuts, types, unités)
├── repository        Interfaces Spring Data JPA (+ projection/ : résultats d'agrégation)
├── service           Logique métier et transactions
├── dto               Objets d'échange validés (Bean Validation), par module
├── controller
│   ├── api           Contrôleurs REST (/api/**), documentés pour Swagger
│   └── web           Pages Thymeleaf : site, espace client, espace livreur (/livreur/**)
│       └── admin     Espace de gestion (/admin/**)
├── config            Configuration, propriétés du restaurant, données de démonstration
├── exception         Exceptions métier + gestion centralisée des erreurs (JSON pour l'API, pages pour le site)
└── security          Spring Security : deux chaînes de filtres, utilisateurs, rôles

src/main/resources
├── templates         public/, account/, auth/, admin/, fragments/, error/
├── static            css/, js/, images/ (photos des plats)
├── application.properties
└── application-mariadb.properties

src/test              Tests JUnit (services, repositories, API, pages) + application-test.properties (H2)
database              schema.sql, data.sql
docs                  captures/ (captures d'écran), postman/ (collection et environnement)
tools                 api-smoke-test.mjs, postman-check.mjs, capture-pages.mjs (Node.js)
```

## 5. Modèle de données

15 entités, 16 tables (avec la table d'association `user_roles`).

```mermaid
erDiagram
    USERS }o--o{ ROLES : "user_roles"
    USERS |o--o| CUSTOMERS : "compte client"
    USERS |o--o| DELIVERY_PERSONS : "compte livreur"
    CATEGORIES ||--o{ DISHES : contient
    DISHES ||--o{ DISH_INGREDIENTS : recette
    INGREDIENTS ||--o{ DISH_INGREDIENTS : "utilisé dans"
    INGREDIENTS ||--o{ STOCK_MOVEMENTS : mouvements
    ORDERS |o--o{ STOCK_MOVEMENTS : "sortie automatique"
    CUSTOMERS ||--o{ ORDERS : passe
    CUSTOMERS ||--o{ RESERVATIONS : réserve
    DINING_TABLES ||--o{ RESERVATIONS : "réservée pour"
    DINING_TABLES |o--o{ ORDERS : "sur place"
    ORDERS ||--|{ ORDER_ITEMS : lignes
    DISHES ||--o{ ORDER_ITEMS : "commandé dans"
    ORDERS ||--o| DELIVERIES : livraison
    DELIVERY_PERSONS |o--o{ DELIVERIES : effectue
```

| Entité | Table | Relations principales |
|---|---|---|
| `Role` | `roles` | ManyToMany avec `User` (table `user_roles`) |
| `User` | `users` | OneToOne optionnel avec `Customer` et `DeliveryPerson` |
| `Customer` | `customers` | OneToMany `Order`, OneToMany `Reservation` |
| `Category` | `categories` | OneToMany `Dish` (sans cascade de suppression) |
| `Dish` | `dishes` | ManyToOne `Category`, OneToMany `DishIngredient` |
| `Ingredient` | `ingredients` | verrou optimiste `@Version` sur le stock |
| `DishIngredient` | `dish_ingredients` | association Plat–Ingrédient avec quantité (unique dish+ingredient) |
| `StockMovement` | `stock_movements` | ManyToOne `Ingredient`, ManyToOne `Order` (sortie automatique) |
| `DiningTable` | `dining_tables` | numéro unique, capacité, zone, statut |
| `Reservation` | `reservations` | ManyToOne `Customer`, ManyToOne `DiningTable` (créneau de 2 h) |
| `Order` | `orders` | ManyToOne `Customer`, ManyToOne `DiningTable`, OneToMany `OrderItem`, OneToOne `Delivery` |
| `OrderItem` | `order_items` | ManyToOne `Order`, ManyToOne `Dish` (prix unitaire figé) |
| `DeliveryPerson` | `delivery_persons` | OneToMany `Delivery` |
| `Delivery` | `deliveries` | OneToOne `Order` (unique), ManyToOne `DeliveryPerson` ; destinataire, téléphone, adresse, instructions |
| `ContactMessage` | `contact_messages` | message du formulaire de contact (traité / non traité, date de traitement) |

Choix de conception :
- le prix unitaire d'une ligne de commande et le total d'une commande sont **figés** à la commande,
  pour que l'historique et les statistiques restent justes si les prix changent ;
- `Order.stockDeducted` empêche la **double déduction** des ingrédients lors des changements de statut ;
- le nom du destinataire, l'adresse et le téléphone de livraison sont portés par `Delivery` : un même client peut
  se faire livrer ailleurs, ou faire livrer quelqu'un d'autre ;
- les énumérations sont stockées en texte (`EnumType.STRING`) : la base reste lisible et l'ordre des valeurs peut évoluer.

## 6. Prérequis

| Outil | Version | Remarque |
|---|---|---|
| JDK | 17 ou plus récent | vérifier avec `java -version` ; le code est compilé pour Java 17 (vérifié avec le JDK 25) |
| Base de données | MySQL 8+ **ou** MariaDB 10.6+ | XAMPP convient (MariaDB, profil `mariadb`) |
| Maven | — | inutile : le wrapper `mvnw` / `mvnw.cmd` télécharge la bonne version |
| Navigateur | récent | Chrome, Edge ou Firefox |
| Node.js (facultatif) | 18+ | pour les outils de `tools/` (collection Postman, recette de l'API, captures) |
| Postman (facultatif) | — | pour importer la collection de `docs/postman` |

Le port **8080** doit être libre (modifiable par `server.port`).

## 7. Configuration MySQL

**MySQL 8** : démarrer le service MySQL. Rien d'autre n'est obligatoire : la base `koul_wakel_db` est créée au
premier lancement (`createDatabaseIfNotExist=true`) et Hibernate crée les tables. Identifiants par défaut : `root`,
sans mot de passe ; pour d'autres identifiants, définir les variables d'environnement avant le lancement :

```powershell
$env:DB_USERNAME = "root"; $env:DB_PASSWORD = "monmotdepasse"
```

**XAMPP / MariaDB** : démarrer « MySQL » depuis le panneau XAMPP, puis lancer l'application avec le profil `mariadb`
(voir [Lancement](#10-lancement)). Le profil utilise le pilote MariaDB, qui annonce la vraie version du serveur à
Hibernate.

**Compte dédié (facultatif)**, conseillé en dehors d'un poste de développement :

```sql
CREATE DATABASE koul_wakel_db CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
CREATE USER 'koulwakel'@'localhost' IDENTIFIED BY 'choisir-un-mot-de-passe';
GRANT ALL PRIVILEGES ON koul_wakel_db.* TO 'koulwakel'@'localhost';
```

puis `DB_USERNAME=koulwakel` et `DB_PASSWORD=…`.

**Scripts SQL (facultatifs)** : l'application crée tout elle-même, mais la base peut aussi être créée à la main.

| Fichier | Contenu |
|---|---|
| `database/schema.sql` | création de la base `koul_wakel_db` et des 16 tables (clés, index, contraintes) — identique au schéma généré par Hibernate |
| `database/data.sql` | données de démonstration : 4 comptes, 6 catégories, 27 plats, 27 ingrédients et 1 754 mouvements, 12 tables, 239 commandes, 22 réservations, 4 livreurs, 75 livraisons |

Import depuis le dossier du projet (MySQL dans le `PATH`, ou `C:\xampp\mysql\bin\mysql.exe` avec XAMPP) :

```powershell
mysql -u root -p --default-character-set=utf8mb4 -e "source database/schema.sql"
```

```powershell
mysql -u root -p --default-character-set=utf8mb4 -e "source database/data.sql"
```

Si la base contient déjà des plats, l'application n'insère pas de données de démonstration (elle crée seulement les
rôles et les comptes de démonstration manquants). Pour repartir de zéro : supprimer la base puis relancer.

```powershell
mysql -u root -p -e "DROP DATABASE IF EXISTS koul_wakel_db;"
```

## 8. Configuration `application.properties`

Fichier `src/main/resources/application.properties` ; chaque propriété peut être surchargée au lancement
(`--propriété=valeur`) ou par variable d'environnement.

| Propriété | Valeur par défaut | Rôle |
|---|---|---|
| `spring.datasource.url` | `jdbc:mysql://localhost:3306/koul_wakel_db?createDatabaseIfNotExist=true…` | base MySQL (profil `mariadb` : pilote MariaDB) |
| `spring.datasource.username` / `password` | `${DB_USERNAME:root}` / `${DB_PASSWORD:}` | identifiants, lus dans les variables d'environnement |
| `spring.jpa.hibernate.ddl-auto` | `update` | création / mise à jour des tables au démarrage |
| `spring.jpa.open-in-view` | `false` | aucune requête SQL pendant le rendu des pages : tout est chargé dans les services |
| `spring.jpa.properties.hibernate.default_batch_fetch_size` | `50` | chargement groupé des associations (évite le N+1) |
| `app.delivery.fee` | `5.00` | frais de livraison (DT) ajoutés au total |
| `app.reservation.opening-time` / `last-slot` | `11:00` / `22:00` | premier et dernier créneau de réservation |
| `app.reservation.cancel-min-hours` | `2` | délai minimal pour qu'un client annule lui-même |
| `app.restaurant.*` | nom, adresse, téléphone, email, zone et délai de livraison, horaires | informations affichées sur le site (accents écrits en `\uXXXX`, le fichier étant lu en ISO-8859-1) |
| `app.demo-data.enabled` | `true` | insertion des données de démonstration si la base n'a aucun plat |
| `app.upload.dir` | `uploads` | dossier des photos de plats envoyées depuis l'espace de gestion |
| `spring.servlet.multipart.max-file-size` | `5MB` | taille maximale d'une photo |
| `spring.thymeleaf.cache` | `false` | modèles relus à chaud (mettre `true` en production) |
| `springdoc.swagger-ui.path` / `api-docs.path` | `/swagger-ui.html` / `/v3/api-docs` | documentation de l'API |

Profils : `mariadb` (XAMPP / MariaDB) ; `test` (`src/test/resources`, base H2 en mémoire pour les tests, aucune base
MySQL nécessaire).

## 9. Installation

1. Récupérer le dossier du projet (archive décompressée ou dépôt cloné) et ouvrir un terminal à sa racine.
2. Vérifier Java :

   ```powershell
   java -version
   ```

3. Démarrer MySQL (ou MySQL dans XAMPP) ; facultatif : importer les scripts SQL (section 7).
4. Compiler et lancer les tests (le premier lancement télécharge Maven et les dépendances) :

   ```powershell
   .\mvnw.cmd clean package
   ```

   Résultat : `target\restaurant-1.0.0.jar`, après exécution des 202 tests. Sous Linux / macOS : `./mvnw clean package`.

## 10. Lancement

Avec MySQL :

```powershell
.\mvnw.cmd spring-boot:run
```

Avec XAMPP / MariaDB :

```powershell
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=mariadb"
```

Ou à partir du fichier construit à l'étape d'installation :

```powershell
java -jar target\restaurant-1.0.0.jar --spring.profiles.active=mariadb
```

L'application est prête quand la console affiche `Started RestaurantApplication`. Au premier lancement, le message
« Données de démonstration insérées » confirme l'insertion du jeu de démonstration : 6 catégories, 27 plats avec
photos, 27 ingrédients et leurs mouvements, 12 tables, 10 clients, environ 240 commandes sur 60 jours, des réservations,
4 livreurs et leurs livraisons. Les dates sont calculées par rapport au jour du lancement.

| Adresse | Contenu |
|---|---|
| http://localhost:8080 | site du restaurant |
| http://localhost:8080/connexion | connexion (comptes ci-dessous) |
| http://localhost:8080/admin | espace de gestion (personnel, administrateur) |
| http://localhost:8080/swagger-ui.html | documentation interactive de l'API |

Arrêt : `Ctrl + C` dans le terminal.

## 11. Comptes de démonstration

Créés au démarrage s'ils n'existent pas (`DataInitializer`).

| Identifiant | Mot de passe | Rôle | Arrive sur |
|---|---|---|---|
| `admin` | `admin123` | ADMIN | `/admin` : toute la gestion, statistiques, comptes |
| `staff` | `staff123` | STAFF | `/admin` : exploitation (commandes, réservations, livraisons, stock…) |
| `livreur` | `livreur123` | DELIVERY_PERSON | `/compte` : ses courses (fiche du livreur Sami Ayari) |
| `client` | `client123` | CUSTOMER | `/compte` : ses commandes et réservations (fiche de la cliente Yasmine Trabelsi) |

La connexion accepte l'identifiant ou l'email du compte. En dehors d'une démonstration, changer ces mots de passe
(menu « Mon compte » ou rubrique Comptes) ou désactiver `app.demo-data.enabled` avant le premier lancement.

## 12. Documentation Swagger et API REST

Documentation interactive : **http://localhost:8080/swagger-ui.html** (description OpenAPI : `/v3/api-docs`).
Pour les routes protégées : bouton **Authorize**, puis un compte de démonstration (HTTP Basic).

| Module | Ressource | Opérations |
|---|---|---|
| Carte | `/api/categories` | CRUD ; suppression refusée si la catégorie a des plats, sauf `?reassignTo=` (déplacement des plats) |
| | `/api/dishes` | CRUD, recherche multicritère paginée (`q`, `categoryId`, `available`, `minPrice`, `maxPrice`), plats d'une catégorie dans une fourchette de prix (`/category/{id}?minPrice&maxPrice&availableOnly`), plats mis en avant (`/featured`), disponibilité, photo (`POST /{id}/image`), recette (`GET/PUT /{id}/ingredients`) |
| Tables et réservations | `/api/tables` | CRUD, statut, tables libres pour un créneau (`/available?date&time&partySize`) |
| | `/api/reservations` | CRUD, recherche (statut, période, table, texte), planning (`/agenda?from&to`, 7 jours par défaut), confirmer / annuler / terminer, suivi et annulation client par référence + email |
| Commandes | `/api/customers` | CRUD, recherche |
| | `/api/orders` | CRUD, recherche multicritère, commandes en cours (`/active`), changement de statut (`PATCH /{id}/status`) |
| Livraisons | `/api/delivery-persons` | CRUD, disponibilité, livreurs disponibles, historique des livraisons |
| | `/api/deliveries` | consultation, modification de l'adresse, affectation d'un livreur, départ / livrée / échec |
| Stock | `/api/ingredients` | CRUD, alertes de stock faible (`/low-stock`) |
| | `/api/stock-movements` | historique filtrable, entrée / sortie manuelle |
| Statistiques | `/api/statistics/dashboard` | indicateurs du tableau de bord (jour, mois, en cours, stock, séries 30 jours / 12 mois, listes) |
| | `/api/statistics/summary` | CA, commandes livrées / totales / annulées, panier moyen, réservations, nouveaux clients, évolution vs période précédente |
| | `/api/statistics/sales/daily`, `/monthly`, `/yearly`, `/hourly`, `/by-type` | chiffre d'affaires par jour, mois, année, heure de la journée, type de commande |
| | `/api/statistics/orders-by-status` | nombre de commandes par statut |
| | `/api/statistics/top-dishes`, `/categories` | plats les plus vendus, catégories les plus populaires (part du CA) |
| | `/api/statistics/top-customers` | nombre de commandes et montant dépensé par client |
| | `/api/statistics/couriers`, `/ingredient-consumption` | activité des livreurs (taux de réussite), ingrédients les plus consommés (coût) |
| Compte | `/api/auth/register`, `/api/me`, `/api/me/password` | inscription d'un client (publique), profil de l'utilisateur connecté, changement de mot de passe |
| Espace client | `/api/me/orders`, `/api/me/reservations` | **ses** commandes (commander, suivre, annuler tant qu'elle est en attente) et **ses** réservations (réserver, annuler) |
| Espace livreur | `/api/me/deliveries`, `/api/me/availability` | **ses** livraisons uniquement (`?active=true` : en cours), départ, livrée, échec, disponibilité |
| Utilisateurs | `/api/users` | comptes : recherche, création, rôles, activation, réinitialisation du mot de passe, suppression |
| Messages de contact | `/api/contact-messages` | messages reçus par le formulaire du site (`?handled=false` : à traiter), consultation, marquer traité (`PATCH /{id}/handled?handled=true`), suppression |

Toute l'API (sauf la carte, les tables libres, la réservation en ligne et son suivi, l'inscription) exige une
authentification : dans Swagger, bouton **Authorize** ; dans Postman, *Authorization → Basic Auth* (déjà réglé dans la
collection fournie). Voir [Sécurité](#sécurité) pour les droits de chaque rôle.

Erreurs : format JSON uniforme (`ApiError` : `timestamp`, `status`, `error`, `message`, `path`, `fieldErrors`) avec
`400` (validation avec détail par champ, JSON illisible, paramètre ou période invalide), `401` (non authentifié,
identifiants incorrects ou compte désactivé), `403` (rôle insuffisant ou jeton CSRF manquant), `404` (introuvable,
y compris la donnée d'un autre client ou d'un autre livreur), `409` (doublon ou règle métier non respectée).

### Statistiques : définitions

- Une **vente** est une commande au statut `LIVREE` (« Livrée / Servie ») ; le **CA** est la somme de leurs totaux
  figés (frais de livraison compris). Les ventes par plat et par catégorie portent sur les lignes de commande
  (hors frais de livraison).
- Périodes : paramètres `from` et `to` au format `AAAA-MM-JJ`, **bornes incluses** ; par défaut les 30 derniers jours
  (12 derniers mois pour la vue mensuelle). En base, les dates-heures sont comparées sur un intervalle `[début, fin[`.
- Les jours ou mois sans vente apparaissent avec 0 (séries continues pour les graphiques).
- L'évolution compare à la période précédente de même durée ; au tableau de bord, le mois en cours est comparé
  aux mêmes jours du mois précédent.
- Une période à l'envers, une date invalide ou une limite hors de `1..50` renvoient `400`.

### Requêtes avancées

Toutes les requêtes sont déclarées dans les repositories et appelées par un service.

| Besoin | Méthode du repository | Technique | Service → route |
|---|---|---|---|
| Plats d'une catégorie dans une fourchette de prix | `DishRepository.findByCategoryIdAndPriceBetweenOrderByPriceAsc` | requête dérivée (`Between`, `OrderBy`) | `DishService.findByCategoryAndPriceRange` → `GET /api/dishes/category/{id}` |
| Idem, plats disponibles uniquement | `DishRepository.findAvailableByCategoryAndPriceRange` | JPQL + `join fetch` | idem avec `availableOnly=true` |
| Recherche de plats multicritère | `DishRepository` (`JpaSpecificationExecutor`) | Specification JPA (critères dynamiques) | `DishService.search` → `GET /api/dishes` |
| Recherche de commandes multicritère | `OrderRepository` (`JpaSpecificationExecutor`) | Specification JPA + jointure client | `OrderService.search` → `GET /api/orders` |
| Recherche clients / réservations / livraisons / mouvements | `CustomerRepository.search`, `ReservationRepository.search`, `DeliveryRepository.search`, `StockMovementRepository.search` | JPQL à paramètres facultatifs (`:p is null or …`), jointures | services correspondants → `GET` de chaque ressource |
| Catégories avec nombre de plats | `CategoryRepository.findAllWithDishCount` | JPQL `left join` + `COUNT` + `GROUP BY`, projection DTO | `CategoryService.findAll` → `GET /api/categories` |
| Tables libres pour un créneau | `DiningTableRepository.findAvailableTables` | JPQL avec sous-requête `NOT IN` | `ReservationService.findAvailableTables` → `GET /api/tables/available` |
| Chevauchement de réservations | `ReservationRepository.existsOverlapping` | JPQL `exists` sur un intervalle d'heures | `ReservationService.create/update` |
| Planning des réservations | `ReservationRepository.findByReservationDateBetweenOrderByReservationDateAscReservationTimeAsc` | requête dérivée | `ReservationService.agenda` → `GET /api/reservations/agenda` |
| Réservations du jour | `ReservationRepository.findByReservationDateAndStatusInOrderByReservationTimeAsc` | requête dérivée (`In`) | `StatisticsService.dashboard` |
| Commandes en cours / en attente / récentes | `OrderRepository.findByStatusNotInOrderByOrderDateAsc`, `findByStatusOrderByOrderDateAsc`, `findTop8ByOrderByOrderDateDesc` | requêtes dérivées (`NotIn`, `Top`, `Pageable`) | `OrderService.findActive`, `StatisticsService.dashboard` |
| Livreurs disponibles | `DeliveryPersonRepository.findByAvailableTrueAndStatusOrderByLastNameAsc` | requête dérivée | `DeliveryPersonService.findAvailable` → `GET /api/delivery-persons/available` |
| Ingrédients sous le seuil, nombre, valeur du stock | `IngredientRepository.findLowStock`, `countLowStock`, `totalStockValue` | JPQL comparant deux colonnes, `COUNT`, `SUM(quantité × prix)` | `IngredientService.findLowStock`, `StatisticsService.dashboard` |
| CA et nombre de commandes d'une période | `OrderRepository.sumRevenue`, `countInPeriod` | JPQL `SUM` / `COUNT`, statut facultatif | `StatisticsService.summary` → `/summary` |
| CA par jour / mois / année | `OrderRepository.salesByDay`, `salesByMonth`, `salesByYear` | JPQL `extract(year/month/day)` + `GROUP BY` | `StatisticsService.dailySales` … → `/sales/daily`, `/monthly`, `/yearly` |
| Ventes par heure | `OrderRepository.salesByHourNative` | **SQL natif** (`HOUR()`), projection interface | `StatisticsService.hourlySales` → `/sales/hourly` |
| Commandes par statut, ventes par type | `OrderRepository.countByStatusInPeriod`, `salesByType` | JPQL `GROUP BY` sur une énumération | `/orders-by-status`, `/sales/by-type` |
| Nombre de commandes par client | `OrderRepository.ordersPerCustomer` | JPQL jointure client, `COUNT` + `SUM`, `GROUP BY`, `ORDER BY` agrégat | `StatisticsService.topCustomers` → `/top-customers` |
| Plats les plus vendus | `OrderItemRepository.findTopDishes` | JPQL jointures ligne → commande → plat → catégorie, `SUM(quantité)`, `GROUP BY` | `StatisticsService.topDishes` → `/top-dishes` |
| Catégories les plus populaires | `OrderItemRepository.salesByCategory` | JPQL jointures, `SUM(prix × quantité)`, `GROUP BY` | `StatisticsService.categorySales` → `/categories` |
| Activité des livreurs | `DeliveryRepository.courierStats` | JPQL `COUNT` + `SUM(CASE WHEN …)` | `StatisticsService.courierStats` → `/couriers` |
| Consommation d'ingrédients | `StockMovementRepository.consumptionByIngredient` | JPQL `SUM(CASE WHEN …)` net (sorties − réintégrations) × prix | `StatisticsService.ingredientConsumption` → `/ingredient-consumption` |
| Nouveaux clients, réservations d'une période | `CustomerRepository.countByCreatedAtGreaterThanEqualAndCreatedAtLessThan`, `ReservationRepository.countByReservationDateBetweenAndStatusNot` | requêtes dérivées de comptage | `StatisticsService.summary` |

Les agrégations JPQL renvoient des **projections typées** (`repository/projection`, records construits par
`select new …`) ; le service les complète (jours sans vente, parts en %, panier moyen, évolution, rang).

## 13. Captures d'écran

Toutes les captures sont dans `docs/captures` (régénérées par `node tools/capture-pages.mjs docs/captures`,
application démarrée sur une base de démonstration).

**Site public**

| | |
|---|---|
| <img src="docs/captures/01-accueil.jpg" width="420" alt="Accueil"><br>Accueil | <img src="docs/captures/02-menu.jpg" width="420" alt="Notre menu"><br>Notre menu |
| <img src="docs/captures/04-fiche-plat.jpg" width="420" alt="Fiche plat"><br>Fiche plat | <img src="docs/captures/05b-panier.jpg" width="420" alt="Panier"><br>Panier |
| <img src="docs/captures/06-reservation.jpg" width="420" alt="Réservation"><br>Réservation | <img src="docs/captures/12-validation-commande.jpg" width="420" alt="Validation de commande"><br>Validation de la commande |

**Espace client et espace livreur**

| | |
|---|---|
| <img src="docs/captures/13-mon-compte.jpg" width="420" alt="Mon compte"><br>Mon compte (client) | <img src="docs/captures/15-suivi-commande.jpg" width="420" alt="Suivi de commande"><br>Suivi d'une commande |
| <img src="docs/captures/l1-espace-livreur.jpg" width="420" alt="Espace livreur"><br>Espace livreur | <img src="docs/captures/lm1-espace-livreur.jpg" width="200" alt="Espace livreur sur mobile"><br>Espace livreur sur téléphone |

**Espace de gestion**

| | |
|---|---|
| <img src="docs/captures/a01-tableau-de-bord.jpg" width="420" alt="Tableau de bord"><br>Tableau de bord | <img src="docs/captures/a02-commandes-en-cours.jpg" width="420" alt="Commandes en cours"><br>Commandes en cours |
| <img src="docs/captures/a04-fiche-commande.jpg" width="420" alt="Fiche commande"><br>Fiche d'une commande | <img src="docs/captures/a08-livraisons.jpg" width="420" alt="Livraisons"><br>Livraisons |
| <img src="docs/captures/a12-stock.jpg" width="420" alt="Stock"><br>Stock | <img src="docs/captures/a18-statistiques.jpg" width="420" alt="Statistiques"><br>Statistiques |

**Sur téléphone**

| | | |
|---|---|---|
| <img src="docs/captures/m1-accueil.jpg" width="200" alt="Accueil mobile"> | <img src="docs/captures/m3-panier.jpg" width="200" alt="Panier mobile"> | <img src="docs/captures/am1-tableau-de-bord.jpg" width="200" alt="Tableau de bord mobile"> |

---

## Sécurité

Spring Security, deux chaînes de filtres :

- **API REST `/api/**`** : sans état côté serveur pour les clients externes (HTTP Basic à chaque requête : Swagger,
  Postman, applications) ; elle accepte aussi la session du site, pour les appels JavaScript des pages.
  Les refus sont renvoyés en JSON (`401` / `403`), sans en-tête `WWW-Authenticate` (pas de fenêtre de connexion
  du navigateur).
- **Site web** : formulaire de connexion `/connexion` (identifiant **ou** email), déconnexion `POST /deconnexion`,
  inscription `/inscription`, espace personnel `/compte`, pages d'erreur 403 / 404 personnalisées.

Mots de passe chiffrés avec **BCrypt** ; règle : 8 à 72 caractères avec au moins une lettre et un chiffre.
Protection **CSRF** : active sur tous les formulaires ; pour l'API, exigée uniquement quand la requête s'appuie sur
le cookie de session (en-tête `X-CSRF-TOKEN`, lu dans la balise `<meta name="_csrf">` des pages), inutile en HTTP
Basic car aucun cookie n'est envoyé automatiquement par le navigateur.

| | Visiteur | CUSTOMER | DELIVERY_PERSON | STAFF | ADMIN |
|---|:---:|:---:|:---:|:---:|:---:|
| Site public : carte, panier, tables libres, réservation en ligne, suivi par référence + email, contact, inscription | ✔ | ✔ | ✔ | ✔ | ✔ |
| Validation d'une commande en ligne (`/commande`), « Mes commandes », « Mes réservations », coordonnées | | ✔ | | | |
| Profil, changement de mot de passe (`/compte`, `/api/me`) | | ✔ | ✔ | ✔ | ✔ |
| Ses commandes et ses réservations (`/api/me/orders`, `/api/me/reservations`) | | ✔ | | | |
| Ses livraisons et sa disponibilité (boutons `/livreur/**`, `/api/me/deliveries`, `/api/me/availability`) | | | ✔ | | |
| Exploitation : commandes, réservations, clients, tables, livraisons, livreurs, stock, recettes, disponibilité des plats, messages de contact | | | | ✔ | ✔ |
| Espace de gestion `/admin` : tableau de bord, commandes, réservations, tables, livraisons, stock (entrées / sorties), livreurs, clients, messages, disponibilité des plats | | | | ✔ | ✔ |
| Création / modification de la carte, des recettes, des tables, des ingrédients, des livreurs | | | | | ✔ |
| Suppressions, statistiques (`/api/statistics`, `/admin/statistiques`), comptes utilisateurs (`/api/users`, `/admin/utilisateurs`) | | | | | ✔ |

- Un client ou un livreur ne voit **que ses propres données** : les requêtes sont filtrées par son identifiant en base
  (`findByIdAndCustomerId`, `findByIdAndDeliveryPersonId`) ; la donnée d'un autre renvoie `404`.
- Un client n'accède jamais au tableau de bord (`/admin/**` → page 403).
- À l'inscription, si l'email est déjà connu du restaurant (client venu sans compte), le compte est rattaché à sa
  fiche existante seulement si le téléphone correspond aussi ; l'historique est alors conservé.
- Gestion des comptes (ADMIN) : un administrateur ne peut ni se désactiver, ni se retirer le rôle ADMIN, ni se
  supprimer, et il reste toujours au moins un administrateur actif. Un compte désactivé ne peut plus se connecter.
  Supprimer un compte conserve la fiche client ou livreur et son historique.

## Tests

```powershell
.\mvnw.cmd test
```

**202 tests JUnit 5, tous réussis** (environ 1 min 20 d'exécution ; `clean package` complet : moins de 3 min).
Aucune base MySQL n'est nécessaire : les tests d'intégration
démarrent l'application complète sur une base **H2 en mémoire en mode MySQL** (profil `test`), avec les mêmes données
de démonstration qu'au premier lancement.

| Niveau | Classes | Tests | Ce qui est vérifié |
|---|---|---:|---|
| Services (unitaires, Mockito) | `OrderServiceTest`, `StockServiceTest`, `DeliveryServiceTest`, `ReservationServiceTest`, `CategoryServiceTest`, `BusinessRulesTest` | 77 | création de commande (total, frais, numéro du jour, prix figés, fusion des lignes), transitions de statut, déduction / réintégration du stock et stock insuffisant, affectation et suivi des livraisons, horaires et chevauchements des réservations, règles de mot de passe et de période |
| Repositories (`@DataJpaTest`) | `MenuRepositoryTest`, `ReservationRepositoryTest`, `StatisticsRepositoryTest` | 21 | requêtes dérivées, JPQL, Specifications, SQL natif `HOUR()` : chevauchements, tables libres, CA, ventes par jour / mois / heure, classements, stock sous le seuil, connexion par identifiant ou email |
| API REST (MockMvc) | `MenuApiTest`, `OrderWorkflowApiTest`, `ReservationApiTest`, `AccountApiTest`, `StatisticsApiTest` | 21 | CRUD et codes HTTP (201, 204, 400, 404, 409), format `ApiError`, cycle complet d'une commande livrée avec contrôle du stock, réservation en ligne, inscription, mot de passe, statistiques **recalculées en SQL** et comparées à l'API |
| Sécurité | `SecurityAccessTest` | 52 | matrice des droits de chaque rôle sur l'API et les pages, refus JSON sans fenêtre du navigateur, redirection après connexion selon le rôle, CSRF |
| Pages | `AdminWebTest`, `CourierAreaWebTest`, `MenuPageWebTest` | 31 | carte rangée par catégorie (grille paginée dès qu'on cherche ou trie), logo et horaires, chaque page de gestion s'affiche, formulaires et messages, boutons de l'espace livreur (départ, livrée, problème, disponibilité) |

### Collection Postman

`docs/postman/koul-wakel-api.postman_collection.json` (et l'environnement `koul-wakel-local.postman_environment.json`) :
**73 requêtes** en 6 dossiers qui enchaînent des parcours réels, chacune avec ses tests :

1. Public (carte, tables libres, réservation, suivi et annulation, inscription) ;
2. Client connecté (commande, suivi, annulation) ;
3. Personnel (commande en livraison de bout en bout, réservations, stock, clients, messages) ;
4. Livreur ;
5. Administrateur (carte, recette, suppressions, comptes, toutes les statistiques) ;
6. Erreurs attendues (401, 403, 404, 400, 409).

Import dans Postman : *Import* → le fichier de collection, puis *Run collection*. Les comptes et l'adresse sont des
variables de la collection (`baseUrl`, `adminUser`…). Sans Postman, la même collection s'exécute avec Node.js :

```powershell
node tools\postman-check.mjs
```

Dernière exécution : 73 requêtes, **122 assertions réussies**, 0 en échec ; la collection peut être relancée
(noms, emails et créneaux uniques à chaque passage).

### Recette complète de l'application

`tools/api-smoke-test.mjs` (Node.js 18+) exerce le CRUD de tous les modules, les règles métier, les requêtes avancées,
les statistiques, la sécurité, le site public, l'espace livreur et l'espace de gestion (**582 vérifications**) :
cohérence des agrégations entre elles (somme des jours = CA de la période, parts ≈ 100 %…), prise en compte immédiate
d'une vente, droits de chaque rôle, cloisonnement des données client / livreur, session navigateur (connexion, cookie,
jeton CSRF, déconnexion), chaque page et chaque formulaire du site et de l'espace de gestion.
Il crée des données de test : à lancer sur une base de démonstration jetable.

```powershell
node tools\api-smoke-test.mjs src\main\resources\static\images\dishes\tiramisu.jpg
```

## Validation finale

| Point vérifié | Résultat | Comment |
|---|:---:|---|
| L'application démarre sans erreur | ✔ | MySQL / MariaDB (profil `mariadb`) et H2 (tests) |
| Connexion MySQL fonctionnelle, tables créées | ✔ | 16 tables créées par Hibernate, identiques à `database/schema.sql` (113 colonnes comparées) |
| Scripts SQL utilisables | ✔ | `schema.sql` puis `data.sql` importés sans erreur dans une base vide |
| CRUD de tous les modules | ✔ | tests API, collection Postman, recette complète |
| Requêtes avancées | ✔ | `@DataJpaTest` sur un jeu de données connu (JPQL, Specifications, SQL natif) |
| Relations JPA | ✔ | commandes ↔ lignes ↔ plats ↔ recettes ↔ ingrédients ↔ mouvements, livraisons ↔ livreurs, comptes ↔ fiches |
| Réservations, commandes, livraisons, stock | ✔ | parcours complets testés (API, pages, espace livreur) |
| Statistiques calculées depuis la base | ✔ | chiffres de l'API comparés à des requêtes SQL directes |
| Authentification et rôles | ✔ | 52 tests de droits + session navigateur dans la recette |
| Frontend relié au backend | ✔ | chaque page de gestion et du site testée, formulaires et boutons fonctionnels |
| Responsive | ✔ | captures sur téléphone (390 px) : site, espace livreur, espace de gestion |
| Données de démonstration | ✔ | insérées au premier lancement, dates relatives au jour du lancement |
| Documentation suffisante pour lancer ailleurs | ✔ | ce document, Swagger, collection Postman, scripts SQL |

## Limites connues

- **Paiement simulé** : sur place ou à la livraison, aucune passerelle bancaire.
- **Pas d'envoi d'email** (aucun serveur de messagerie) : la réponse aux messages de contact ouvre la messagerie de
  l'utilisateur ; un mot de passe oublié se réinitialise par l'administrateur.
- Les photos envoyées sont stockées dans le dossier `uploads` du serveur (à sauvegarder avec la base).
- Les mots de passe des comptes de démonstration sont publics : à changer avant toute mise en ligne.

## Avancement

- [x] Sprint 1 : configuration, architecture, base de données, entités, données de démonstration
- [x] Sprint 2 : repositories, services, DTO validés, API REST CRUD, gestion centralisée des erreurs, règles métier
- [x] Sprint 3 : requêtes avancées, règles métier, statistiques
- [x] Sprint 4 : authentification, sécurité, rôles (connexion, inscription, espaces client / livreur, gestion des comptes)
- [x] Sprint 5 : site public (accueil, carte, panier, commande, réservation, contact) et espace client
- [x] Sprint 6 : tableau de bord et espace de gestion
- [x] Sprint 7 : tests (202), espace livreur sur le site, collection Postman, documentation, validation finale

Crédits photos : [Unsplash](https://unsplash.com) (licence Unsplash).
