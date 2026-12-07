# Orange Wholesale International — Click & New BSS AI Agent

Assistant IA interne (100 % souverain et hébergé en local) destiné aux équipes **Orange Wholesale International (OWI)** pour interagir en langage naturel avec le **portail Click**, les APIs **Nouveau BSS (TM Forum)** et la base documentaire contractuelle (SLA, contrats câbles sous-marins).

---

## Architecture Technique

```text
+-----------------------------------------------------------------------+

|  UTILISATEUR INTERNE ORANGE WHOLESALE (Commercial / NOC / Support)    |
+-----------------------------------+-----------------------------------+
                                    | HTTP / HTTPS (+ JWT en prod)
                                    v
+-----------------------------------------------------------------------+

|  FRONTEND ANGULAR 20+ (owi-click-ui :4200)                            |
|  - ChatComponent (TS / HTML / CSS)                                    |
|  - AgentService + Intercepteur Auth                                   |
+-----------------------------------+-----------------------------------+
                                    | REST JSON (/api/chat, /api/upload-pdf)
                                    v
+-----------------------------------------------------------------------+

|  BACKEND JAVA 17 + SPRING BOOT 3.4 + SPRING AI (owi-click-agent :8080)|
|  - Profils Spring : 'dev' (local ouvert) / 'prod' (Keycloak JWT)      |
|  - Mémoire conversationnelle par session                              |
|  - Base Vectorielle PDF persistante sur disque (SimpleVectorStore)    |
|  - Outils Click (@Tool) + Garde-fou Human-in-the-Loop                 |
+---------------+-----------------------------------+-------------------+

                |                                   |
   Local API    |                                   | REST / TM Forum Open APIs
   (100% privé) |                                   |
                v                                   v
+-------------------------------+   +-----------------------------------+

|  OLLAMA ON-PREMISE (:11434)   |   |  API GATEWAY CLICK / NOUVEAU BSS  |
|  - LLM : qwen3.5:4b           |   |  - Ordering-eCare (TMF620 / 622)  |
|  - Embeddings : mxbai-embed   |   |  - Support-eCare (TMF621)         |
+-------------------------------+   +-----------------------------------+
```

---

## Fonctionnalités Clés

1. **Orchestration Multi-Outils (`@Tool` + `RestClient`) :**
    * **Devis & Faisabilité (`TMF620`) :** Vérification temps réel des capacités et tarifs entre PoPs (ex. *Bizerte ↔ Marseille* sur câble sous-marin Hannibal / SEA-ME-WE).
    * **Support & Incidents (`TMF621`) :** Consultation des tickets de panne et maintenances préventives.
    * **Commande Sécurisée (`TMF622`) :** Exécution d'une commande de bande passante **uniquement après confirmation humaine explicite** (*Human-in-the-Loop*).
2. **RAG Documentaire Persistant (PDF) :**
    * Upload à chaud de contrats ou fiches SLA au format PDF depuis l'interface web.
    * Indexation locale via `mxbai-embed-large` et sauvegarde persistante sur disque (`owi-vector-store.json`).
3. **Confidentialité & Souveraineté des Données :**
    * Exécution 100 % locale via **Ollama** (`qwen3.5:4b`), garantissant qu'aucune donnée tarifaire ou réseau ne quitte l'infrastructure interne.

---

## Prérequis

* **Java 17+** & **Maven 3.9+**
* **Node.js 20+** & **Angular CLI**
* **Ollama** installé en local avec les deux modèles suivants :
  ```bash
  ollama pull qwen3.5:4b
  ollama pull mxbai-embed-large
  ```

---

## Lancement en Développement Local (Profil `dev`)

### 1. Démarrer le Backend Java (Spring Boot)
Par défaut, `application.properties` utilise `spring.profiles.active=dev` (sans Keycloak) :
```bash
cd owi-click-agent
./mvnw spring-boot:run
```
*Serveur accessible sur `http://localhost:8080`.*

### 2. Démarrer le Frontend Angular
```bash
cd owi-click-ui
npm install
ng serve
```
*Interface accessible sur `http://localhost:4200`.*

---

## Déploiement Conteneurisé (Docker Compose — Profil `prod`)

Pour lancer l'ensemble de la stack (**Ollama + Spring Boot + Angular/Nginx**) :

```bash
docker-compose up --build -d
```

Pensez à activer le profil sécurisé en production via la variable d'environnement :
```bash
SPRING_PROFILES_ACTIVE=prod
```
