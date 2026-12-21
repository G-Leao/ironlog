# Regras de negócio

Este documento descreve as regras como o código as aplica hoje. Valores marcados como *iniciais* são calibrações que podem mudar com o uso real.

## Experiência (XP)

Toda concessão passa pelo `ProgressionService`. A interface nunca decide quanto XP alguém recebe.

| Dificuldade | XP |
|---|---:|
| Easy | 25 |
| Moderate | 60 |
| Hard | 120 |
| Elite | 220 |
| Extreme | 400 |

Cada concessão pertence a uma categoria, com regra própria:

| Categoria | Origem | Limite por dia | XP |
|---|---|---|---|
| Atividade | Sessão de treino | 2 | Valor da dificuldade |
| Autodeclarada | Missão concluída sem treino | 1 | No máximo Moderate |
| Descanso | Missão de descanso planejada | 1 | 10 fixos |
| Desafio | Desafio concluído | Sem limite | Valor da dificuldade |

Regras gerais:

1. **Execução válida.** Registros no futuro não geram XP. Uma atividade realizada há mais de 72 horas continua registrada, mas não gera XP.
2. **Uma vez por origem.** O par (usuário, categoria, origem) só concede XP uma vez. A restrição existe no banco e é reforçada por bloqueio do perfil.
3. **Limite diário.** Concessões já estornadas deixam de contar no limite do dia.
4. **Falhar não tira XP.** Perder uma missão ou desafio não gera transação negativa.
5. **Correção gera estorno.** Corrigir um treino registra uma transação negativa vinculada à original. A transação original não é apagada. Uma origem estornada não volta a pagar.
6. **Histórico imutável.** A tabela de transações não aceita `UPDATE` (gatilho no banco).
7. **Atualização atômica.** A transação de XP e o saldo do perfil mudam na mesma operação.

### Níveis e patentes

XP total para chegar ao nível *n*: `25 × (n − 1) × (n + 2)`.

| Nível | Patente | XP total para entrar |
|:---:|---|---:|
| 1–4 | Base | 0 |
| 5–9 | Ferro | 700 |
| 10–19 | Aço | 2.700 |
| 20–34 | Titânio | 10.450 |
| 35+ | Tungstênio | 31.450 |

## Missões

Estados: pendente, em andamento, concluída, perdida e cancelada.

- **Criação.** A data planejada não pode estar no passado. O prazo é opcional e, sem ele, vale a data planejada.
- **Edição.** Só missões abertas. Mudar a data ou a categoria conta como novo planejamento.
- **Iniciar.** Só missões pendentes, a partir do dia planejado.
- **Concluir.** A partir do dia planejado e dentro do prazo. A conclusão manual é autodeclarada.
- **Cancelar.** Só até o fim do dia planejado.
- **Perdida.** Missão aberta com prazo vencido vira perdida. O sistema aplica isso no acesso, sem depender de tarefa agendada.
- **Descanso.** Só rende XP se foi planejado antes do dia começar.
- **Por treino.** Um treino pode concluir uma missão da mesma modalidade (ou personalizada), realizado entre a data planejada e o prazo. O XP vem do treino. Cada missão é concluída por no máximo um treino, e cada treino conclui no máximo uma missão.
- **Histórico.** Criação, edições e mudanças de estado ficam registradas.

### Teto de dificuldade

A dificuldade que vale é a menor entre a escolhida e o teto do usuário:

| Situação | Teto |
|---|---|
| Menos de 14 dias de conta, ou menos de 4 missões concluídas em 28 dias | Hard |
| De 4 a 11 missões concluídas em 28 dias | Elite |
| 12 ou mais missões concluídas em 28 dias | Extreme |

### Sugestões de missões

Regras simples, sem IA. Cada sugestão mostra o motivo.

- **Hoje:** uma missão para cada modalidade de treino prevista na semana configurada.
- **Amanhã:** uma missão de descanso, se a semana prevê descanso (para ser planejada com antecedência).
- Missões sugeridas nascem como Moderate. Uma sugestão não aparece se já existe missão da mesma data e categoria ou se foi recusada.

## Treinos

Validações de plausibilidade (o sistema não prova o treino, mas barra o impossível):

- Duração entre 5 minutos e 6 horas. Treino no futuro é recusado.
- Corrida: distância de 100 m a 100 km. A partir de 1 km, o ritmo não pode ser mais rápido que 2:30 por km.
- Musculação e calistenia: ao menos uma série, cada uma com exercício e repetições ou tempo.
- Judô: tipo (aula, técnica ou randori).

XP de treino avulso: 60 (Moderate) com 20 minutos ou mais, e 25 (Easy) abaixo disso.

### Recordes

Calculados dos treinos válidos, então corrigir um treino ajusta os recordes. Só conta como "novo recorde" superar uma marca anterior, não a primeira marca.

- Corrida mais longa e melhor ritmo (só treinos de 3 km ou mais).
- Por exercício: carga máxima e repetições máximas sem carga.

### Avaliações físicas

Os indicadores vêm apenas de avaliações registradas pelo usuário. XP não altera nenhum deles.

| Indicador | Teste | Intervalo aceito | Melhor |
|---|---|---|---|
| Força | Barras fixas, máximo de repetições | 0 a 100 | Maior |
| Resistência | Corrida de 5 km, tempo | 10 min a 2 h | Menor |
| Velocidade | Corrida de 400 m, tempo | 40 s a 5 min | Menor |
| Mobilidade | Sentar e alcançar | −30 a 60 cm | Maior |

A evolução é sempre medida contra a primeira avaliação do próprio usuário. A data da avaliação não pode ser futura.

## Consistência

Definição usada na tela inicial, nos gráficos e nos desafios:

```
consistência = cumpridas ÷ (cumpridas + perdidas), arredondada para baixo
```

- Janelas de 7 e 30 dias, pela data planejada da missão.
- **Ficam fora do cálculo:** missões de descanso, missões canceladas, missões ainda abertas e dias sem planejamento. Descanso planejado nunca conta como falha.
- Sem compromissos no período, o resultado é "sem dados", nunca 0% nem 100%.

### Alerta de recuperação

Com 6 dias seguidos de treino (terminando hoje ou ontem), a tela sugere um dia de descanso. É um aviso informativo, não orientação médica, e não altera nenhuma pontuação.

## Desafios

Metas mensuráveis com prazo de até 90 dias, começando hoje ou depois. O progresso é calculado dos registros válidos e não existe campo editável.

| Meta | Intervalo | O que conta |
|---|---|---|
| Distância de corrida | 1 a 500 km | Soma das corridas válidas na janela |
| Quantidade de treinos | 1 a 100 | Treinos válidos (de uma modalidade ou de qualquer uma) |
| Repetições de um exercício | 1 a 5.000 | Soma das repetições do exercício |
| Consistência | 50% a 100% | Consistência da janela, avaliada só no fim; exige 14 dias e ao menos 8 compromissos |
| Melhorar um recorde | 1 | Melhor ritmo ou corrida mais longa na janela contra a melhor marca anterior; exige marca anterior |

- **Tolerância.** Treinos registrados até 48 horas depois do fim do prazo ainda contam.
- **Conclusão.** Ao atingir a meta, o desafio é concluído e paga a recompensa uma única vez. Consistência só conclui depois do fim do período.
- **Sem recompensa retroativa.** Treinos anteriores ao início não contam.
- **Correção.** Se um treino corrigido fazia o desafio atingir a meta, o desafio é reavaliado e o XP é estornado. O desafio não paga uma segunda vez.
- **Vencimento.** Sem atingir a meta depois da tolerância, o desafio vira "não concluído".

### Dificuldade e recompensa (valores iniciais)

A recompensa usa a menor entre a dificuldade pedida, o tamanho da meta e o teto do usuário.

| Meta | Easy | Moderate | Hard | Elite | Extreme |
|---|---|---|---|---|---|
| Distância (km) | até 9,9 | 10 | 25 | 50 | 100 |
| Treinos | até 2 | 3 | 6 | 10 | 16 |
| Repetições | até 29 | 30 | 100 | 250 | 500 |
| Consistência (%) | até 59 | 60 | 75 | 85 | 95 |
| Recorde | n/a | sempre Moderate | | | |

Cada coluna indica o valor mínimo da meta para aquela dificuldade.

### Desafios sugeridos pelo sistema

| Sugestão | Regra |
|---|---|
| Plano de treinos de 14 dias | 75% dos dias de treino da semana, em 14 dias (mínimo de 2) |
| Evolução na corrida | 10% acima da média de 14 dias, calculada sobre os últimos 28 dias, com ao menos 3 km corridos |
| Consistência de 30 dias | Taxa dos últimos 30 dias mais 5 pontos (entre 60% e 90%), com ao menos 8 compromissos no período |

Uma sugestão fica oculta enquanto houver um desafio ativo igual ou depois de ser recusada, por 7 dias.

## Conquistas

Onze conquistas, todas ligadas a fatos registrados:

| Conquista | Condição |
|---|---|
| Primeiro treino | Um treino válido registrado |
| Primeira missão | Uma missão concluída |
| Primeiro desafio | Um desafio concluído |
| Primeira avaliação | Uma avaliação física registrada |
| 10 treinos | 10 treinos válidos |
| 50 km corridos | 50 km acumulados em corridas válidas |
| Mês consistente | 80% de consistência nos últimos 30 dias, com ao menos 8 compromissos |
| Patentes Ferro, Aço, Titânio e Tungstênio | Níveis 5, 10, 20 e 35 |

- São verificadas quando o usuário registra um treino, conclui uma missão ou desafio, registra uma avaliação ou abre a lista.
- Uma vez conquistada, a conquista é permanente.
- Nenhuma depende de dias seguidos de treino, para não incentivar sobrecarga.

## Mensagens do sistema

- Seis contextos: abertura, missão concluída, nível, missão perdida, recorde e desafio iniciado, cada um com 2 ou 3 textos.
- A mensagem menos exibida recentemente vence, então o mesmo texto não se repete em sequência.
- A abertura aparece no máximo a cada 12 horas. Se uma missão venceu ontem, a mensagem de abertura é a de missão perdida.
