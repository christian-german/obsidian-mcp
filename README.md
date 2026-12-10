# obsidian-mcp

Serveur MCP Java sécurisé, basé sur Spring Boot 4.1, Spring AI 2.0 et le
transport **Streamable HTTP**.

## Fonctionnalités

- endpoint MCP conforme au protocole sur `POST/GET /mcp` ;
- authentification JWT OAuth2/OIDC avec Spring Security Resource Server ;
- découverte de l'Authorization Server via OIDC ou RFC 8414 à partir de
  `issuer-uri` ;
- métadonnées OAuth Protected Resource (RFC 9728) sur
  `/.well-known/oauth-protected-resource` et
  `/.well-known/oauth-protected-resource/mcp` ;
- challenge `401 WWW-Authenticate` contenant `resource_metadata` et les scopes ;
- health checks Spring Boot Actuator ;
- image Docker multi-architecture et publication automatique dans GHCR.

Le projet expose `server_info` ainsi que les outils Obsidian suivants :

- `list_vault_root` : liste la racine du vault ;
- `list_vault_directory` : liste le contenu direct d'un dossier ;
- `list_vault_tree` : liste récursivement les dossiers du vault, sans les notes ni les autres fichiers ;
- `read_vault_file` : lit un fichier UTF-8 ;
- `search_vault` : recherche littéralement du texte, sans tenir compte de la casse ;
- `insert_note_content` : ajoute du contenu à la fin d'une note Markdown existante ;
- `create_note` : crée une note Markdown dans un dossier existant du vault ;
- `delete_note` : supprime définitivement une note Markdown existante à partir de son chemin relatif, extension `.md` incluse ;
- `create_vault_folder` : crée un dossier et ses parents manquants dans le vault.

Tous les chemins transmis aux outils sont relatifs à la racine du vault. Les
chemins absolus, traversées `..` et liens symboliques sortant du vault sont refusés.

## Configuration

| Variable | Obligatoire en production | Exemple |
| --- | --- | --- |
| `OAUTH2_ISSUER_URI` | oui | `https://id.example.com/realms/obsidian` |
| `MCP_RESOURCE_URI` | oui | `https://mcp.example.com/mcp` |
| `MCP_RESOURCE_METADATA_URI` | oui | `https://mcp.example.com/.well-known/oauth-protected-resource` |
| `MCP_SCOPES` | non | `obsidian.read,obsidian.write` |
| `OBSIDIAN_MCP_VAULT` | oui | `/vault` |

L'issuer doit publier soit
`/.well-known/openid-configuration` (OIDC), soit
`/.well-known/oauth-authorization-server` (RFC 8414), et fournir un JWKS.
Spring Security valide automatiquement la signature, `iss`, `exp` et `nbf`.

Les propriétés propres à l'application sont regroupées sous `obsidian-mcp.*`
dans `application.properties`, dont `obsidian-mcp.vault` et
`obsidian-mcp.security.*`.
Les valeurs `localhost` présentes dans `application.properties` sont uniquement des
valeurs de développement. Utilisez des URL HTTPS publiques en production.

## Construire et lancer

Prérequis : JDK 21 et Maven 3.9+.

```bash
mvn verify
java -jar target/obsidian-mcp-0.1.0-SNAPSHOT.jar
```

Avec Docker :

```bash
docker build \
  --build-arg APP_UID="$(id -u)" \
  --build-arg APP_GID="$(id -g)" \
  -t obsidian-mcp .
docker run --rm -p 8080:8080 \
  -v /chemin/vers/votre/vault:/vault \
  -e OAUTH2_ISSUER_URI=https://id.example.com/realms/obsidian \
  -e OBSIDIAN_MCP_VAULT=/vault \
  -e MCP_RESOURCE_URI=https://mcp.example.com/mcp \
  -e MCP_RESOURCE_METADATA_URI=https://mcp.example.com/.well-known/oauth-protected-resource \
  obsidian-mcp
```

Les arguments `APP_UID` et `APP_GID` donnent à l'utilisateur `spring` du
conteneur la même identité que le propriétaire du vault sur l'hôte. Sans cette
correspondance, le vault peut être lisible mais rester non modifiable. Avec une
image déjà construite, la même correction peut être appliquée au lancement :

```bash
docker run --user "$(id -u):$(id -g)" ...
```

Vérifier la découverte :

```bash
curl https://mcp.example.com/.well-known/oauth-protected-resource
curl -i https://mcp.example.com/mcp
```

La seconde requête doit répondre `401` avec un challenge similaire à :

```text
WWW-Authenticate: Bearer resource_metadata="https://mcp.example.com/.well-known/oauth-protected-resource", scope="obsidian.read obsidian.write"
```

## Publication GHCR

Le workflow `.github/workflows/docker.yml` :

- construit `linux/amd64` et `linux/arm64` sur les pull requests ;
- pousse sur `ghcr.io/christian-german/obsidian-mcp` lors d'un push sur `main`,
  d'un tag `v*.*.*`, ou d'un lancement manuel ;
- publie les tags de branche, SHA, version sémantique et `latest` ;
- génère une attestation de provenance.

Le workflow utilise uniquement le `GITHUB_TOKEN` fourni par GitHub. Dans les
paramètres du dépôt, les GitHub Actions doivent avoir la permission d'écriture
sur les packages.

## Limite de responsabilité OAuth

`obsidian-mcp` est un **Resource Server**, pas un Authorization Server. Il
publie la découverte requise par MCP et vérifie les access tokens. L'écran de
connexion, le consentement, PKCE, l'émission des tokens et éventuellement
l'enregistrement dynamique des clients appartiennent à l'Authorization Server
OIDC choisi.
