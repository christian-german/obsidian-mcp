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

Le projet expose un outil MCP minimal `server_info`. Les futurs outils Obsidian
peuvent être ajoutés avec `@McpTool`.

## Configuration

| Variable | Obligatoire en production | Exemple |
| --- | --- | --- |
| `OAUTH2_ISSUER_URI` | oui | `https://id.example.com/realms/obsidian` |
| `MCP_RESOURCE_URI` | oui | `https://mcp.example.com/mcp` |
| `MCP_RESOURCE_METADATA_URI` | oui | `https://mcp.example.com/.well-known/oauth-protected-resource` |
| `MCP_SCOPES` | non | `obsidian.read,obsidian.write` |

L'issuer doit publier soit
`/.well-known/openid-configuration` (OIDC), soit
`/.well-known/oauth-authorization-server` (RFC 8414), et fournir un JWKS.
Spring Security valide automatiquement la signature, `iss`, `exp` et `nbf`.

Les valeurs `localhost` présentes dans `application.yml` sont uniquement des
valeurs de développement. Utilisez des URL HTTPS publiques en production.

## Construire et lancer

Prérequis : JDK 21 et Maven 3.9+.

```bash
mvn verify
java -jar target/obsidian-mcp-0.1.0-SNAPSHOT.jar
```

Avec Docker :

```bash
docker build -t obsidian-mcp .
docker run --rm -p 8080:8080 \
  -e OAUTH2_ISSUER_URI=https://id.example.com/realms/obsidian \
  -e MCP_RESOURCE_URI=https://mcp.example.com/mcp \
  -e MCP_RESOURCE_METADATA_URI=https://mcp.example.com/.well-known/oauth-protected-resource \
  obsidian-mcp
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
