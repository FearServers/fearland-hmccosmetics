# FearLand — descoberta das instruções

A autoridade comum é o `AGENTS.md` do meta-repositório FearLand, não uma cópia neste repositório. Antes de decidir ou alterar, confirma que foi carregado integralmente; se não foi, lê-o explicitamente.

## Localizar e validar a fonte

1. Confirma a raiz deste Git com `git rev-parse --show-toplevel` e a sua identidade pela tarefa autorizada, remotes e documentação. Não deduzas identidade apenas do nome da pasta.
2. Procura a raiz FearLand nos antecessores do checkout. Numa worktree externa, usa `git rev-parse --path-format=absolute --git-common-dir` e `git worktree list --porcelain` para localizar o checkout principal e procura nos seus antecessores, não apenas nos da worktree temporária.
3. O candidato deve ser um Git independente com `AGENTS.md` e `tools/workspace.toml`. Confirma branch/HEAD e a revisão autorizada na tarefa. Para um componente registado, confirma que o caminho no inventário corresponde a um checkout com o mesmo Git common dir desta sessão. Nome ou remote semelhantes, por si só, não validam essa correspondência.
4. Se estás a manter o próprio template ou a preparar um plugin novo ainda não registado, confirma esse âmbito na tarefa e regista a ausência no inventário como esperada. Valida a identidade do repositório e a fonte comum pela revisão/localização autorizada. A ausência no inventário não bloqueia esse trabalho autorizado, mas não autoriza editar o inventário, executar onboarding de infraestrutura, configurar CI, credenciais ou deploy.
5. Lê o `AGENTS.md` comum e resolve os seus links relativamente à raiz FearLand. Regras específicas deste repositório só complementam a fonte comum, dentro da precedência nela definida.

Se a descoberta automática falhar, usa a localização do meta fornecida na tarefa e valida-a como acima. Se estiver ausente, ambígua, inacessível ou numa revisão incompatível, reporta a limitação e pede a localização/revisão correta antes de decisões dependentes dessas regras. Não escolhas outra cópia apenas pelo nome, não recuperes políticas antigas do histórico nem inventes substitutos. A exceção de onboarding não dispensa uma fonte comum validada.

## Clientes, skills e agentes

Esta ponte exige leitura; um link Markdown não é um import. Codex não deve presumir suporte aos imports `@` do Claude. No Claude, confirma `/memory` ou `/context` e usa o adaptador `CLAUDE.md`. No Antigravity, se este ficheiro não aparecer nas instruções carregadas, fornece explicitamente este `AGENTS.md` à sessão e segue a descoberta acima; carregamento automático não está garantido.

Seleciona apenas skills relevantes em `.claude/skills/` da raiz FearLand. Se não aparecerem no cliente, lê o `SKILL.md` canónico e reporta a falha. Para subagentes Claude, consulta o `CLAUDE.md` comum; inicia na raiz FearLand se `/agents` não os descobrir. Cópias locais antigas não são a fonte canónica. Não sincronizes nem copies catálogos para resolver a descoberta.
