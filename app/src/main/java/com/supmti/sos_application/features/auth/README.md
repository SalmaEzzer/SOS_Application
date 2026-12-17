# Authentification Android

Aucun écran final de connexion ou d'inscription n'est encore présent. DebugAuthScreen.kt est un diagnostic réseau réservé au build debug.

La fondation réseau d'authentification est déjà dans le package core/network : SosApi, AuthRepository, SessionManager, stockage de jetons chiffré, rotation/renouvellement et gestion des erreurs. Les classes ont des tests unitaires et instrumentés. Les écrans de production doivent réutiliser ces composants et le contrat de docs/API.md; ne créez pas un client HTTP ou un stockage parallèle.

Le flux de réinitialisation ne peut pas confirmer l'envoi d'un email tant qu'un fournisseur réel n'est pas configuré. Voir docs/team/MEMBER_01.md pour la mission d'intégration UI.
