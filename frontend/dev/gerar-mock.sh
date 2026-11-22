#!/usr/bin/env bash
# Gera os JSON de exemplo usados por dev/servidor.ps1. Rode: bash dev/gerar-mock.sh
set -e
cd "$(dirname "$0")"
mkdir -p mock && cd mock

cat > POST-auth-renovar.json <<'E'
{"token":"tok-dev","usuario":{"id":1,"nome":"Henrique Storai","email":"henrique.storai@auditorio.local","papel":"ORGANIZADOR"}}
E
cp POST-auth-renovar.json POST-auth-login.json
cat > auth-microsoft.json <<'E'
{"habilitado":true,"url":"/oauth2/authorization/microsoft"}
E
cat > notificacoes-nao-lidas.json <<'E'
{"quantidade":2}
E
cat > organizadores.json <<'E'
[{"id":1,"sigla":"FCI","nome":"Faculdade de Computação e Informática"},{"id":2,"sigla":"FCI-EXT","nome":"Coordenação de Extensão da FCI"},{"id":3,"sigla":"IAM","nome":"Centro Mackenzie de Inteligência Artificial"}]
E
cat > eventos.json <<'E'
[{"id":1,"titulo":"Semana da FCI 2026","descricao":"Cinco dias de palestras, oficinas e hackathon sobre computação.","dataInicio":"2026-11-24","dataFim":"2026-11-28","status":"ABERTO","statusExibicao":"ABERTO","organizadorId":1,"organizadorNome":"Faculdade de Computação e Informática"},
{"id":2,"titulo":"AI Talks · Novembro","descricao":"Encontro mensal sobre ética e aplicações de IA.","dataInicio":"2026-11-19","dataFim":"2026-11-19","status":"ABERTO","statusExibicao":"ABERTO","organizadorId":3,"organizadorNome":"Centro Mackenzie de Inteligência Artificial"},
{"id":3,"titulo":"Hackathon 2026","descricao":"48 horas em equipes.","dataInicio":"2026-10-01","dataFim":"2026-10-02","status":"ABERTO","statusExibicao":"ENCERRADO"},
{"id":4,"titulo":"Workshop de Kotlin","descricao":"","dataInicio":"2026-11-10","dataFim":"2026-11-10","status":"CANCELADO","statusExibicao":"CANCELADO","motivoCancelamento":"Palestrante indisponível."}]
E
cat > eventos-1.json <<'E'
{"id":1,"titulo":"Semana da FCI 2026","descricao":"Cinco dias de palestras, oficinas e hackathon sobre computação.","dataInicio":"2026-11-24","dataFim":"2026-11-28","status":"ABERTO","statusExibicao":"ABERTO","organizadorId":1,"organizadorNome":"Faculdade de Computação e Informática"}
E
cat > gestao-dashboard.json <<'E'
[{"eventoId":1,"titulo":"Semana da FCI 2026","dataInicio":"2026-11-24","dataFim":"2026-11-28","statusExibicao":"ABERTO","totalSessoes":2,"vagas":840,"confirmadas":702,"extras":0,"emEspera":12,"canceladas":4,"ocupacaoPercentual":84,"organizadorNome":"Faculdade de Computação e Informática","sessoes":[
 {"sessaoId":11,"titulo":"Abertura: o futuro da computação","tipo":"PALESTRA","dataInicio":"2026-11-24","horaInicio":"19:00:00","dataFim":"2026-11-24","horaFim":"21:00:00","espacoNome":"Auditório Ruy Barbosa","vagas":800,"confirmadas":662,"extras":0,"emEspera":0,"canceladas":3,"vagasRestantes":138,"momento":"FUTURA"},
 {"sessaoId":12,"titulo":"Oficina de Python para dados","tipo":"OFICINA","dataInicio":"2026-11-25","horaInicio":"14:00:00","dataFim":"2026-11-25","horaFim":"17:00:00","espacoNome":"Lab. de Computação 3","vagas":40,"confirmadas":40,"extras":0,"emEspera":12,"canceladas":1,"vagasRestantes":0,"momento":"FUTURA"}]},
{"eventoId":2,"titulo":"AI Talks · Novembro","dataInicio":"2026-11-19","dataFim":"2026-11-19","statusExibicao":"ABERTO","totalSessoes":1,"vagas":150,"confirmadas":96,"extras":2,"emEspera":0,"canceladas":0,"ocupacaoPercentual":64,"sessoes":[{"sessaoId":21,"titulo":"IA na pesquisa de graduação","tipo":"PALESTRA","dataInicio":"2026-11-19","horaInicio":"19:00:00","dataFim":"2026-11-19","horaFim":"20:30:00","espacoNome":"Auditório João Calvino","vagas":150,"confirmadas":96,"extras":2,"emEspera":0,"canceladas":0,"vagasRestantes":54,"momento":"FUTURA"}]},
{"eventoId":3,"titulo":"Hackathon 2026","dataInicio":"2026-10-01","dataFim":"2026-10-02","statusExibicao":"ENCERRADO","totalSessoes":1,"vagas":120,"confirmadas":96,"extras":0,"emEspera":0,"canceladas":2,"ocupacaoPercentual":80,"sessoes":[{"sessaoId":31,"titulo":"Maratona","tipo":"HACKATHON","dataInicio":"2026-10-01","horaInicio":"09:00:00","dataFim":"2026-10-02","horaFim":"18:00:00","espacoNome":"Lab. de Computação 3","vagas":120,"confirmadas":96,"extras":0,"emEspera":0,"canceladas":2,"vagasRestantes":24,"momento":"ENCERRADA"}]},
{"eventoId":4,"titulo":"Workshop de Kotlin","dataInicio":"2026-11-10","dataFim":"2026-11-10","statusExibicao":"CANCELADO","totalSessoes":0,"vagas":0,"confirmadas":0,"extras":0,"emEspera":0,"canceladas":0,"ocupacaoPercentual":0,"sessoes":[]}]
E
cat > sessoes.json <<'E'
[{"id":11,"eventoId":1,"titulo":"Abertura: o futuro da computação","descricao":"Palestra de abertura.","tipo":"PALESTRA","dataInicio":"2026-11-24","horaInicio":"19:00:00","dataFim":"2026-11-24","horaFim":"21:00:00","espacoId":1,"espacoNome":"Auditório Ruy Barbosa","nomePalestrante":"Profa. Helena Duarte","nomeMonitor":"","vagas":800},
{"id":12,"eventoId":1,"titulo":"Oficina de Python para dados","descricao":"","tipo":"OFICINA","dataInicio":"2026-11-25","horaInicio":"14:00:00","dataFim":"2026-11-25","horaFim":"17:00:00","espacoId":3,"espacoNome":"Lab. de Computação 3","nomePalestrante":"Rafael Lima","nomeMonitor":"Bruno","vagas":40}]
E
cat > espacos.json <<'E'
[{"id":1,"nome":"Auditório Ruy Barbosa","tipo":"FISICO","predioId":1,"predioNome":"Prédio 19","capacidade":800,"recursos":["Projetor 4K","Acessibilidade","Wi-Fi"],"status":"ATIVO","statusExibicao":"ATIVO","observacao":""},
{"id":2,"nome":"Auditório João Calvino","tipo":"FISICO","predioId":2,"predioNome":"Prédio 45","capacidade":150,"recursos":["Som"],"status":"ATIVO","statusExibicao":"OCUPADO"},
{"id":3,"nome":"Lab. de Computação 3","tipo":"FISICO","predioId":3,"predioNome":"Prédio 31","capacidade":40,"recursos":["40 computadores"],"status":"ATIVO","statusExibicao":"ATIVO"},
{"id":4,"nome":"Sala Teams FCI","tipo":"ONLINE","capacidade":null,"plataformaOnline":"Microsoft Teams","linkOnline":"https://teams.microsoft.com","recursos":[],"status":"ATIVO","statusExibicao":"ATIVO"},
{"id":5,"nome":"Anfiteatro Mackenzista","tipo":"HIBRIDO","predioId":4,"predioNome":"Prédio 30","capacidade":300,"plataformaOnline":"Teams","recursos":[],"status":"INATIVO","statusExibicao":"INATIVO","observacao":"Em reforma até março de 2027."}]
E
cat > campi.json <<'E'
[{"id":1,"nome":"Higienópolis","cidade":"São Paulo","ativo":true},{"id":2,"nome":"Alphaville","cidade":"Barueri","ativo":true}]
E
cat > predios.json <<'E'
[{"id":1,"campusId":1,"campusNome":"Higienópolis","nome":"Prédio 19","ativo":true},{"id":2,"campusId":1,"campusNome":"Higienópolis","nome":"Prédio 45","ativo":true},{"id":3,"campusId":1,"campusNome":"Higienópolis","nome":"Prédio 31","ativo":true},{"id":4,"campusId":1,"campusNome":"Higienópolis","nome":"Prédio 30","ativo":false}]
E
cat > usuarios.json <<'E'
[{"id":1,"nome":"Henrique Storai","email":"henrique.storai@auditorio.local","papel":"ORGANIZADOR","temSenha":true,"contaMicrosoft":false},{"id":7,"nome":"Ana Silva Oliveira","email":"ana.oliveira@mackenzista.com.br","papel":"PARTICIPANTE","temSenha":false,"contaMicrosoft":true},{"id":8,"nome":"Bruno Reis","email":"bruno.reis@gmail.com","papel":"ASSISTENTE","temSenha":true,"contaMicrosoft":false}]
E
cat > catalogo-eventos.json <<'E'
[{"id":1,"titulo":"Semana da FCI 2026","descricao":"Cinco dias de palestras, oficinas e hackathon sobre computação. Vale certificado.","dataInicio":"2026-11-24","dataFim":"2026-11-28","sessoesDisponiveis":3,"organizadorNome":"Faculdade de Computação e Informática"},{"id":2,"titulo":"AI Talks · Novembro","descricao":"","dataInicio":"2026-11-19","dataFim":"2026-11-19","sessoesDisponiveis":1}]
E
cat > catalogo-sessoes.json <<'E'
[{"sessaoId":21,"eventoId":2,"eventoTitulo":"AI Talks · Novembro","titulo":"IA na pesquisa de graduação","descricao":"Como a IA está mudando a pesquisa na graduação, com perguntas no final.","tipo":"PALESTRA","dataInicio":"2026-11-19","horaInicio":"19:00:00","dataFim":"2026-11-19","horaFim":"20:30:00","espacoNome":"Auditório João Calvino","espacoTipo":"FISICO","predioNome":"Prédio 45","campusNome":"Higienópolis","nomePalestrante":"Profa. Helena Duarte","vagas":150,"vagasRestantes":54,"emEspera":0,"lotada":false,"minhaInscricaoId":null,"minhaSituacao":null,"minhaPosicaoFila":null},
{"sessaoId":11,"eventoId":1,"eventoTitulo":"Semana da FCI 2026","titulo":"Abertura: o futuro da computação","descricao":"","tipo":"PALESTRA","dataInicio":"2026-11-24","horaInicio":"19:00:00","dataFim":"2026-11-24","horaFim":"21:00:00","espacoNome":"Auditório Ruy Barbosa","espacoTipo":"FISICO","predioNome":"Prédio 19","campusNome":"Higienópolis","nomePalestrante":null,"vagas":800,"vagasRestantes":138,"emEspera":0,"lotada":false,"minhaInscricaoId":91,"minhaSituacao":"CONFIRMADA","minhaPosicaoFila":null},
{"sessaoId":12,"eventoId":1,"eventoTitulo":"Semana da FCI 2026","titulo":"Oficina de Python para dados","descricao":"Pandas e gráficos do zero.","tipo":"OFICINA","dataInicio":"2026-11-25","horaInicio":"14:00:00","dataFim":"2026-11-25","horaFim":"17:00:00","espacoNome":"Lab. de Computação 3","espacoTipo":"FISICO","nomePalestrante":"Rafael Lima","vagas":40,"vagasRestantes":0,"emEspera":12,"lotada":true,"minhaInscricaoId":null,"minhaSituacao":null,"minhaPosicaoFila":null},
{"sessaoId":13,"eventoId":1,"eventoTitulo":"Semana da FCI 2026","titulo":"Painel com egressos","descricao":"","tipo":"SEMINARIO","dataInicio":"2026-11-26","horaInicio":"10:00:00","dataFim":"2026-11-26","horaFim":"11:30:00","espacoNome":"Sala Teams FCI","espacoTipo":"ONLINE","vagas":300,"vagasRestantes":280,"emEspera":0,"lotada":false,"minhaInscricaoId":null,"minhaSituacao":null,"minhaPosicaoFila":null}]
E
cat > inscricoes-minhas.json <<'E'
[{"inscricaoId":91,"status":"CONFIRMADA","extra":false,"momento":"FUTURA","posicaoFila":null,"podeCancelar":true,"criadaEm":"2026-11-03T14:02:00Z","sessaoId":11,"sessaoTitulo":"Abertura: o futuro da computação","tipo":"PALESTRA","dataInicio":"2026-11-24","horaInicio":"19:00:00","dataFim":"2026-11-24","horaFim":"21:00:00","espacoNome":"Auditório Ruy Barbosa","eventoId":1,"eventoTitulo":"Semana da FCI 2026","eventoCancelado":false},
{"inscricaoId":92,"status":"EM_ESPERA","extra":false,"momento":"FUTURA","posicaoFila":3,"podeCancelar":true,"criadaEm":"2026-11-04T10:00:00Z","sessaoId":12,"sessaoTitulo":"Oficina de Python para dados","tipo":"OFICINA","dataInicio":"2026-11-25","horaInicio":"14:00:00","dataFim":"2026-11-25","horaFim":"17:00:00","espacoNome":"Lab. de Computação 3","eventoId":1,"eventoTitulo":"Semana da FCI 2026","eventoCancelado":false},
{"inscricaoId":93,"status":"CANCELADA","extra":false,"momento":"FUTURA","podeCancelar":false,"criadaEm":"2026-11-01T10:00:00Z","sessaoId":41,"sessaoTitulo":"Kotlin na prática","tipo":"WORKSHOP","dataInicio":"2026-11-10","horaInicio":"09:00:00","dataFim":"2026-11-10","horaFim":"12:00:00","espacoNome":"Sala 404","eventoId":4,"eventoTitulo":"Workshop de Kotlin","eventoCancelado":true,"motivoCancelamentoEvento":"Palestrante indisponível."}]
E
cat > notificacoes.json <<'E'
[{"id":1,"titulo":"Você conseguiu uma vaga!","mensagem":"Saiu uma vaga em Oficina de Python para dados e ela é sua.","lida":false,"criadaEm":"2026-11-05T21:10:00Z"},{"id":2,"titulo":"Inscrição confirmada","mensagem":"Você está inscrito em Abertura: o futuro da computação.","lida":true,"criadaEm":"2026-11-03T14:02:00Z"}]
E
cat > assistente-sessoes.json <<'E'
[{"sessaoId":51,"titulo":"Oficina de Git","eventoTitulo":"Semana da FCI 2026","dataInicio":"2026-11-05","horaInicio":"19:00:00","dataFim":"2026-11-05","horaFim":"22:00:00","espacoNome":"Lab. de Computação 3","vagas":40,"confirmadas":36,"extras":1,"vagasRestantes":3,"momento":"EM_ANDAMENTO","podeRegistrarExtra":true,"situacao":"Em andamento: 3 vagas livres."}]
E
cat > gestao-eventos-1-inscricoes.json <<'E'
[{"inscricaoId":1,"sessaoId":11,"sessaoTitulo":"Abertura: o futuro da computação","nome":"Ana Silva Oliveira","email":"ana.oliveira@mackenzista.com.br","temConta":true,"status":"CONFIRMADA","extra":false,"posicaoFila":null,"criadaEm":"2026-11-03T14:02:00Z"},{"inscricaoId":2,"sessaoId":12,"sessaoTitulo":"Oficina de Python para dados","nome":"Carlos Mendes","email":"carlos@gmail.com","temConta":true,"status":"EM_ESPERA","extra":false,"posicaoFila":1,"criadaEm":"2026-11-04T09:15:00Z"}]
E
cp gestao-eventos-1-inscricoes.json gestao-sessoes-1-inscricoes.json
echo "$(ls | wc -l) arquivos em dev/mock"
