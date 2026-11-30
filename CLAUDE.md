@AGENTS.md

# Claude neste repositório

O import carrega a ponte local, não as regras comuns. Localiza a raiz FearLand conforme essa ponte. Confirma em `/memory` ou `/context` se o `CLAUDE.md` e o `AGENTS.md` comuns já foram carregados; lê explicitamente os que faltarem, sem repetir os já presentes. Numa worktree, não assumes que `../../CLAUDE.md` aponta para o meta-repositório.
