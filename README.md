# HMCCosmetics — FearLand

Fork FearLand do HMCCosmetics para Paper. Mantém a funcionalidade de cosméticos do projeto original, com suporte a armazenamento PostgreSQL e ajustes de integração para a rede FearLand.

## Requisitos e configuração

Requer Paper e HibiscusCommons. Nexo e outras integrações visuais são opcionais. O comando base é `/hmccosmetics`, com aliases `/cosmetic` e `/cosmetics`.

A configuração padrão está em `common/src/main/resources/config.yml`. Para usar PostgreSQL, configure `database-settings.type` e os campos de ligação; a palavra-passe pode vir da variável de ambiente `FEARLAND_API_DB_PASSWORD`. As cosméticas podem exigir `permission`, `category-permission` ou ambas.

## Integração FearLand

Quando PostgreSQL está selecionado, a persistência guarda os cosméticos do jogador na base de dados e serializa as alterações de forma ordenada. As notas de implementação, concorrência, testes e limitações estão em [docs/fearland.md](docs/fearland.md). Os passos de teste visual e de rede estão descritos aí, incluindo a evidência datada.

## Desenvolvimento

O artefacto local pode ser criado com:

```sh
./gradlew shadowJar
```

Este comando cria o JAR em `build/libs` sem executar a tarefa `build`, que também copia o artefacto para o servidor de teste local.

## Projeto original

- [Página Spigot](https://www.spigotmc.org/resources/100107/)
- [Polymart](https://polymart.org/resource/1879)
- [Documentação HibiscusMC](https://docs.hibiscusmc.com/)
- [Suporte HibiscusMC no Discord](https://discord.gg/pcm8kWrdNt)
