#!/usr/bin/env bash
# Dados de exemplo da Sprint 4 (RA, presença, códigos, materiais, voluntários, certificados, relatórios).
# Rode depois do gerar-mock.sh: bash dev/gerar-mock.sh && bash dev/gerar-mock-sprint4.sh
# Sobrescreve os arquivos da Sprint 3 que ganharam campos novos.
set -e
cd "$(dirname "$0")"
mkdir -p mock && cd mock

USUARIO='{"id":1,"nome":"Henrique Storai","email":"henrique.storai@auditorio.local","papel":"ORGANIZADOR","temSenha":true,"contaMicrosoft":false,"ra":"10308763","modalidade":"PRESENCIAL","precisaInformarRa":false}'
echo "{\"token\":\"tok-dev\",\"usuario\":$USUARIO}" > POST-auth-renovar.json
cp POST-auth-renovar.json POST-auth-login.json
cp POST-auth-renovar.json POST-auth-cadastro.json
echo "$USUARIO" > auth-me.json
echo "$USUARIO" > PUT-auth-perfil.json

cat > usuarios.json <<'E'
[{"id":1,"nome":"Henrique Storai","email":"henrique.storai@auditorio.local","papel":"ORGANIZADOR","temSenha":true,"contaMicrosoft":false,"ra":"10308763","modalidade":"PRESENCIAL"},
{"id":7,"nome":"Ana Silva Oliveira","email":"ana.oliveira@mackenzista.com.br","papel":"PARTICIPANTE","temSenha":false,"contaMicrosoft":true,"ra":"32145678","modalidade":"EAD"},
{"id":8,"nome":"Bruno Reis","email":"bruno.reis@gmail.com","papel":"ASSISTENTE","temSenha":true,"contaMicrosoft":false,"ra":"32200417","modalidade":"PRESENCIAL"},
{"id":9,"nome":"Carla Mendes","email":"carla.mendes@mackenzista.com.br","papel":"PARTICIPANTE","temSenha":true,"contaMicrosoft":false,"ra":"32311902","modalidade":"PRESENCIAL"}]
E

cat > sessoes.json <<'E'
[{"id":11,"eventoId":1,"titulo":"Abertura: o futuro da computação","descricao":"Palestra de abertura.","tipo":"PALESTRA","dataInicio":"2026-11-24","horaInicio":"19:00:00","dataFim":"2026-11-24","horaFim":"21:00:00","espacoId":1,"espacoNome":"Auditório Ruy Barbosa","nomePalestrante":"Profa. Helena Duarte","nomeMonitor":"","vagas":800,"espacoTipo":"HIBRIDO","espacoCapacidade":800,"toleranciaAtiva":true,"toleranciaMinutos":15,"vagasLiberadasEm":null,"cargaHoraria":2,"cargaHorariaEfetiva":2,"codigosExigidos":2,"aceitaPresencial":true,"aceitaOnline":true},
{"id":12,"eventoId":1,"titulo":"Oficina de Python para dados","descricao":"","tipo":"OFICINA","dataInicio":"2026-11-20","horaInicio":"14:00:00","dataFim":"2026-11-20","horaFim":"17:00:00","espacoId":3,"espacoNome":"Lab. de Computação 3","nomePalestrante":"Rafael Lima","nomeMonitor":"Bruno","vagas":40,"espacoTipo":"FISICO","espacoCapacidade":40,"toleranciaAtiva":false,"toleranciaMinutos":null,"vagasLiberadasEm":null,"cargaHoraria":null,"cargaHorariaEfetiva":3,"codigosExigidos":1,"aceitaPresencial":true,"aceitaOnline":false}]
E

cat > gestao-dashboard.json <<'E'
[{"eventoId":1,"titulo":"Semana da FCI 2026","dataInicio":"2026-11-20","dataFim":"2026-11-28","statusExibicao":"ABERTO","totalSessoes":2,"vagas":840,"confirmadas":702,"extras":3,"emEspera":12,"canceladas":4,"ocupacaoPercentual":84,"organizadorNome":"Faculdade de Computação e Informática","imagemUrl":null,"sessoes":[
 {"sessaoId":11,"titulo":"Abertura: o futuro da computação","tipo":"PALESTRA","dataInicio":"2026-11-24","horaInicio":"19:00:00","dataFim":"2026-11-24","horaFim":"21:00:00","espacoNome":"Auditório Ruy Barbosa","vagas":800,"confirmadas":662,"extras":0,"emEspera":0,"canceladas":3,"vagasRestantes":138,"momento":"EM_ANDAMENTO","online":118,"ausentes":0,"comPresenca":402,"toleranciaAtiva":true,"toleranciaMinutos":15,"vagasLiberadas":false},
 {"sessaoId":12,"titulo":"Oficina de Python para dados","tipo":"OFICINA","dataInicio":"2026-11-20","horaInicio":"14:00:00","dataFim":"2026-11-20","horaFim":"17:00:00","espacoNome":"Lab. de Computação 3","vagas":40,"confirmadas":40,"extras":3,"emEspera":12,"canceladas":1,"vagasRestantes":0,"momento":"ENCERRADA","online":0,"ausentes":4,"comPresenca":39,"toleranciaAtiva":false,"toleranciaMinutos":null,"vagasLiberadas":true}]},
{"eventoId":2,"titulo":"AI Talks · Novembro","dataInicio":"2026-11-19","dataFim":"2026-11-19","statusExibicao":"ABERTO","totalSessoes":1,"vagas":150,"confirmadas":96,"extras":2,"emEspera":0,"canceladas":0,"ocupacaoPercentual":64,"sessoes":[{"sessaoId":21,"titulo":"IA na pesquisa de graduação","tipo":"PALESTRA","dataInicio":"2026-11-19","horaInicio":"19:00:00","dataFim":"2026-11-19","horaFim":"20:30:00","espacoNome":"Auditório João Calvino","vagas":150,"confirmadas":96,"extras":2,"emEspera":0,"canceladas":0,"vagasRestantes":54,"momento":"ENCERRADA","online":0,"ausentes":6,"comPresenca":90,"toleranciaAtiva":false,"toleranciaMinutos":null,"vagasLiberadas":false}]}]
E

cat > catalogo-sessoes.json <<'E'
[{"sessaoId":11,"eventoId":1,"eventoTitulo":"Semana da FCI 2026","titulo":"Abertura: o futuro da computação","descricao":"Palestra de abertura, transmitida ao vivo.","tipo":"PALESTRA","dataInicio":"2026-11-24","horaInicio":"19:00:00","dataFim":"2026-11-24","horaFim":"21:00:00","espacoNome":"Auditório Ruy Barbosa","espacoTipo":"HIBRIDO","predioNome":"Prédio 19","campusNome":"Higienópolis","nomePalestrante":"Profa. Helena Duarte","vagas":800,"vagasRestantes":0,"emEspera":4,"lotada":true,"minhaInscricaoId":null,"minhaSituacao":null,"minhaPosicaoFila":null,"aceitaPresencial":true,"aceitaOnline":true,"meuModo":null,"cargaHoraria":2},
{"sessaoId":13,"eventoId":1,"eventoTitulo":"Semana da FCI 2026","titulo":"Painel com egressos","descricao":"","tipo":"SEMINARIO","dataInicio":"2026-11-26","horaInicio":"10:00:00","dataFim":"2026-11-26","horaFim":"11:30:00","espacoNome":"Sala Teams FCI","espacoTipo":"ONLINE","vagas":0,"vagasRestantes":0,"emEspera":0,"lotada":false,"minhaInscricaoId":95,"minhaSituacao":"CONFIRMADA","minhaPosicaoFila":null,"aceitaPresencial":false,"aceitaOnline":true,"meuModo":"ONLINE","cargaHoraria":1.5},
{"sessaoId":14,"eventoId":1,"eventoTitulo":"Semana da FCI 2026","titulo":"Oficina de Git","descricao":"Branches e pull requests do zero.","tipo":"OFICINA","dataInicio":"2026-11-27","horaInicio":"14:00:00","dataFim":"2026-11-27","horaFim":"17:00:00","espacoNome":"Lab. de Computação 3","espacoTipo":"FISICO","predioNome":"Prédio 31","campusNome":"Higienópolis","nomePalestrante":"Rafael Lima","vagas":40,"vagasRestantes":12,"emEspera":0,"lotada":false,"minhaInscricaoId":null,"minhaSituacao":null,"minhaPosicaoFila":null,"aceitaPresencial":true,"aceitaOnline":false,"meuModo":null,"cargaHoraria":3}]
E
cat > POST-inscricoes.json <<'E'
{"inscricaoId":96,"sessaoId":11,"status":"CONFIRMADA","posicaoFila":null,"mensagem":"Inscrição online confirmada. Na hora da transmissão, digite os códigos em Minhas inscrições."}
E

cat > inscricoes-minhas.json <<'E'
[{"inscricaoId":95,"status":"CONFIRMADA","extra":false,"momento":"EM_ANDAMENTO","posicaoFila":null,"podeCancelar":false,"criadaEm":"2026-11-03T14:02:00Z","sessaoId":13,"sessaoTitulo":"Painel com egressos","tipo":"SEMINARIO","dataInicio":"2026-11-22","horaInicio":"10:00:00","dataFim":"2026-11-22","horaFim":"11:30:00","espacoNome":"Sala Teams FCI","eventoId":1,"eventoTitulo":"Semana da FCI 2026","eventoCancelado":false,"modo":"ONLINE","entradaEm":null,"saidaEm":null,"presente":false,"perdeuVaga":false,"codigosInformados":1,"codigosExigidos":2,"podeInformarCodigo":true},
{"inscricaoId":91,"status":"CONFIRMADA","extra":false,"momento":"EM_ANDAMENTO","posicaoFila":null,"podeCancelar":false,"criadaEm":"2026-11-03T14:02:00Z","sessaoId":11,"sessaoTitulo":"Abertura: o futuro da computação","tipo":"PALESTRA","dataInicio":"2026-11-22","horaInicio":"19:00:00","dataFim":"2026-11-22","horaFim":"21:00:00","espacoNome":"Auditório Ruy Barbosa","eventoId":1,"eventoTitulo":"Semana da FCI 2026","eventoCancelado":false,"modo":"PRESENCIAL","entradaEm":"2026-11-22T22:02:00Z","saidaEm":null,"presente":true,"perdeuVaga":false,"codigosInformados":0,"codigosExigidos":1,"podeInformarCodigo":false},
{"inscricaoId":92,"status":"EM_ESPERA","extra":false,"momento":"FUTURA","posicaoFila":3,"podeCancelar":true,"criadaEm":"2026-11-04T10:00:00Z","sessaoId":14,"sessaoTitulo":"Oficina de Git","tipo":"OFICINA","dataInicio":"2026-11-27","horaInicio":"14:00:00","dataFim":"2026-11-27","horaFim":"17:00:00","espacoNome":"Lab. de Computação 3","eventoId":1,"eventoTitulo":"Semana da FCI 2026","eventoCancelado":false,"modo":"PRESENCIAL","presente":false,"perdeuVaga":false,"codigosInformados":0,"codigosExigidos":1,"podeInformarCodigo":false},
{"inscricaoId":94,"status":"AUSENTE","extra":false,"momento":"ENCERRADA","posicaoFila":null,"podeCancelar":false,"criadaEm":"2026-11-01T10:00:00Z","sessaoId":12,"sessaoTitulo":"Oficina de Python para dados","tipo":"OFICINA","dataInicio":"2026-11-20","horaInicio":"14:00:00","dataFim":"2026-11-20","horaFim":"17:00:00","espacoNome":"Lab. de Computação 3","eventoId":1,"eventoTitulo":"Semana da FCI 2026","eventoCancelado":false,"modo":"PRESENCIAL","presente":false,"perdeuVaga":true,"codigosInformados":0,"codigosExigidos":1,"podeInformarCodigo":false}]
E
cat > POST-inscricoes-1-codigo.json <<'E'
{"inscricaoId":95,"codigosInformados":2,"codigosExigidos":2,"presencaValidada":true,"mensagem":"Código aceito (2 de 2). Sua presença online está confirmada."}
E

cat > certificados-meus.json <<'E'
[{"id":31,"codigo":"K7QM-2XPA-9RTD","tipo":"PARTICIPANTE","sessaoId":12,"nome":"Henrique Storai","ra":"10308763","email":"henrique.storai@auditorio.local","eventoTitulo":"Semana da FCI 2026","sessaoTitulo":"Oficina de Python para dados","dataSessao":"2026-11-20","cargaHoraria":3.0,"modo":"PRESENCIAL","funcao":null,"emitidoEm":"2026-11-21T12:00:00Z","pdfUrl":"/api/publico/certificados/K7QM-2XPA-9RTD/pdf","validacaoUrl":"/validar-certificado.html?codigo=K7QM-2XPA-9RTD"},
{"id":32,"codigo":"P3LW-8ZQA-1MCE","tipo":"VOLUNTARIO","sessaoId":21,"nome":"Henrique Storai","ra":"10308763","email":"henrique.storai@auditorio.local","eventoTitulo":"AI Talks · Novembro","sessaoTitulo":"IA na pesquisa de graduação","dataSessao":"2026-11-19","cargaHoraria":1.5,"modo":null,"funcao":"Monitor de porta","emitidoEm":"2026-11-20T09:00:00Z","pdfUrl":"/api/publico/certificados/P3LW-8ZQA-1MCE/pdf","validacaoUrl":"/validar-certificado.html?codigo=P3LW-8ZQA-1MCE"}]
E
cat > publico-certificados-K7QM-2XPA-9RTD.json <<'E'
{"valido":true,"codigo":"K7QM-2XPA-9RTD","tipo":"PARTICIPANTE","nome":"Henrique Storai","raMascarado":"****8763","eventoTitulo":"Semana da FCI 2026","sessaoTitulo":"Oficina de Python para dados","dataSessao":"2026-11-20","cargaHoraria":3.0,"modo":"PRESENCIAL","funcao":null,"emitidoEm":"2026-11-21T12:00:00Z"}
E

cat > assistente-sessoes.json <<'E'
[{"sessaoId":11,"titulo":"Abertura: o futuro da computação","eventoTitulo":"Semana da FCI 2026","dataInicio":"2026-11-22","horaInicio":"19:00:00","dataFim":"2026-11-22","horaFim":"21:00:00","espacoNome":"Auditório Ruy Barbosa","vagas":800,"confirmadas":662,"extras":0,"vagasRestantes":138,"momento":"EM_ANDAMENTO","podeRegistrarExtra":true,"situacao":"Em andamento: 138 vagas livres.","portaAberta":true,"podeInscrever":false,"presentes":402,"online":118,"ausentes":0,"emEspera":0,"aceitaPresencial":true,"aceitaOnline":true,"podeGerarCodigo":true,"toleranciaAtiva":true,"toleranciaMinutos":15,"fimTolerancia":"2026-11-22T19:15:00","vagasLiberadas":false},
{"sessaoId":14,"titulo":"Oficina de Git","eventoTitulo":"Semana da FCI 2026","dataInicio":"2026-11-22","horaInicio":"21:30:00","dataFim":"2026-11-22","horaFim":"23:00:00","espacoNome":"Lab. de Computação 3","vagas":40,"confirmadas":28,"extras":0,"vagasRestantes":12,"momento":"FUTURA","podeRegistrarExtra":false,"situacao":"Começa às 21:30. A porta abre às 21:00.","portaAberta":false,"podeInscrever":true,"presentes":0,"online":0,"ausentes":0,"emEspera":0,"aceitaPresencial":true,"aceitaOnline":false,"podeGerarCodigo":false,"toleranciaAtiva":false,"toleranciaMinutos":null,"fimTolerancia":null,"vagasLiberadas":false}]
E
cat > POST-assistente-sessoes-1-presencas.json <<'E'
{"resultado":"NAO_INSCRITO","cor":"VERMELHO","mensagem":"Carla Mendes não está inscrita nesta sessão.","inscricaoId":null,"nome":"Carla Mendes","ra":"32311902","ead":false,"status":null,"modo":null,"extra":false,"entradaEm":null,"saidaEm":null,"metodo":null,"posicaoFila":null,"podeRegistrarExtra":true,"podeInscrever":false,"vagasRestantes":138}
E
cat > POST-assistente-sessoes-1-extras.json <<'E'
{"resultado":"PRESENCA_REGISTRADA","cor":"VERDE","mensagem":"Presença registrada como extra: Carla Mendes.","inscricaoId":402,"nome":"Carla Mendes","ra":"32311902","ead":false,"status":"CONFIRMADA","modo":"PRESENCIAL","extra":true,"entradaEm":"2026-11-22T22:11:00Z","saidaEm":null,"metodo":"MANUAL","posicaoFila":null,"podeRegistrarExtra":false,"podeInscrever":false,"vagasRestantes":137}
E
cp POST-assistente-sessoes-1-extras.json POST-assistente-sessoes-1-inscricoes.json
cat > assistente-sessoes-1-participantes.json <<'E'
[{"inscricaoId":341,"usuarioId":7,"nome":"Ana Silva Oliveira","ra":"32145678","ead":true,"status":"CONFIRMADA","modo":"PRESENCIAL","extra":false,"posicaoFila":null,"entradaEm":null,"saidaEm":null,"metodo":null,"presente":false},
{"inscricaoId":342,"usuarioId":8,"nome":"Bruno Reis","ra":"32200417","ead":false,"status":"CONFIRMADA","modo":"PRESENCIAL","extra":false,"posicaoFila":null,"entradaEm":"2026-11-22T21:58:00Z","saidaEm":null,"metodo":"CARTAO","presente":true}]
E
cat > assistente-sessoes-1-codigos.json <<'E'
[{"id":4,"sessaoId":11,"codigo":"K7QM2X","validoDe":"2026-11-22T22:00:00Z","validoAte":"2030-01-01T00:00:00Z","valeAgora":true,"usos":87,"criadoPor":"Bruno Reis"},
{"id":3,"sessaoId":11,"codigo":"T9PB4R","validoDe":"2026-11-22T21:45:00Z","validoAte":"2026-11-22T21:55:00Z","valeAgora":false,"usos":102,"criadoPor":"Bruno Reis"}]
E
cat > POST-assistente-sessoes-1-codigos.json <<'E'
{"id":5,"sessaoId":11,"codigo":"M2WD8K","validoDe":"2026-11-22T22:10:00Z","validoAte":"2030-01-01T00:00:00Z","valeAgora":true,"usos":0,"criadoPor":"Henrique Storai"}
E

cat > gestao-sessoes-1-inscricoes.json <<'E'
[{"inscricaoId":341,"sessaoId":11,"sessaoTitulo":"Abertura: o futuro da computação","nome":"Ana Silva Oliveira","email":"ana.oliveira@mackenzista.com.br","temConta":true,"status":"CONFIRMADA","extra":false,"posicaoFila":null,"criadaEm":"2026-11-03T14:02:00Z","ra":"32145678","ead":true,"modo":"ONLINE","entradaEm":null,"saidaEm":null,"presencaMetodo":"CODIGO_ONLINE","codigosInformados":2,"presente":true,"ausenteEm":null},
{"inscricaoId":342,"sessaoId":11,"sessaoTitulo":"Abertura: o futuro da computação","nome":"Bruno Reis","email":"bruno.reis@gmail.com","temConta":true,"status":"CONFIRMADA","extra":false,"posicaoFila":null,"criadaEm":"2026-11-04T09:15:00Z","ra":"32200417","ead":false,"modo":"PRESENCIAL","entradaEm":"2026-11-22T21:58:00Z","saidaEm":null,"presencaMetodo":"CARTAO","codigosInformados":0,"presente":true,"ausenteEm":null},
{"inscricaoId":343,"sessaoId":11,"sessaoTitulo":"Abertura: o futuro da computação","nome":"Diego Prado","email":"diego@gmail.com","temConta":true,"status":"AUSENTE","extra":false,"posicaoFila":null,"criadaEm":"2026-11-05T09:15:00Z","ra":"32411111","ead":false,"modo":"PRESENCIAL","entradaEm":null,"saidaEm":null,"presencaMetodo":null,"codigosInformados":0,"presente":false,"ausenteEm":"2026-11-22T22:15:00Z"}]
E
cp gestao-sessoes-1-inscricoes.json gestao-eventos-1-inscricoes.json
cat > PUT-gestao-sessoes-1-tolerancia.json <<'E'
{"id":11,"toleranciaAtiva":true,"toleranciaMinutos":20,"vagasLiberadasEm":null}
E
cat > POST-gestao-sessoes-1-liberar-vagas.json <<'E'
{"vagasLiberadas":3,"mensagem":"3 vaga(s) liberada(s). Quem não chegou foi avisado por e-mail."}
E
cat > gestao-sessoes-1-materiais.json <<'E'
[{"id":9,"sessaoId":11,"tipo":"PPTX","titulo":"Slides da abertura","nomeOriginal":"abertura.pptx","contentType":"application/vnd.openxmlformats-officedocument.presentationml.presentation","tamanhoBytes":4821331,"anotacoes":"Versão final apresentada.","temArquivo":true,"enviadoPor":"Henrique Storai","enviadoEm":"2026-11-22T20:10:00Z"},
{"id":10,"sessaoId":11,"tipo":"NOTA","titulo":"Gravação","nomeOriginal":null,"contentType":null,"tamanhoBytes":null,"anotacoes":"Gravação: https://youtu.be/exemplo\nReferência: Russell & Norvig, cap. 1","temArquivo":false,"enviadoPor":"Henrique Storai","enviadoEm":"2026-11-22T21:40:00Z"},
{"id":11,"sessaoId":11,"tipo":"FOTO","titulo":"Auditório cheio","nomeOriginal":"IMG_2041.jpg","contentType":"image/jpeg","tamanhoBytes":2310044,"anotacoes":null,"temArquivo":true,"enviadoPor":"Bruno Reis","enviadoEm":"2026-11-22T22:05:00Z"}]
E
cat > gestao-materiais-1-download.json <<'E'
{"url":"https://example.com/arquivo-de-exemplo","expiraEm":"2030-01-01T00:00:00Z"}
E
cat > gestao-sessoes-1-voluntarios.json <<'E'
[{"id":1,"sessaoId":11,"usuarioId":8,"nome":"Bruno Reis","email":"bruno.reis@gmail.com","ra":"32200417","funcao":"Monitor de porta","marcadoPor":"Henrique Storai","marcadoEm":"2026-11-20T10:00:00Z","certificadoEmitido":false}]
E
cat > gestao-sessoes-1-certificados.json <<'E'
[{"id":31,"codigo":"K7QM-2XPA-9RTD","tipo":"PARTICIPANTE","sessaoId":12,"nome":"Henrique Storai","ra":"10308763","email":"","eventoTitulo":"Semana da FCI 2026","sessaoTitulo":"Oficina de Python para dados","dataSessao":"2026-11-20","cargaHoraria":3.0,"modo":"PRESENCIAL","funcao":null,"emitidoEm":"2026-11-21T12:00:00Z","pdfUrl":"/api/publico/certificados/K7QM-2XPA-9RTD/pdf","validacaoUrl":"/validar-certificado.html?codigo=K7QM-2XPA-9RTD"}]
E
cat > POST-gestao-sessoes-1-certificados.json <<'E'
{"participantesEmitidos":35,"voluntariosEmitidos":2,"jaEmitidos":1,"semPresenca":4,"mensagem":"35 certificado(s) de participação e 2 de voluntário emitido(s). As pessoas foram avisadas por e-mail."}
E

cat > gestao-relatorios-sessoes.json <<'E'
{"inicio":"2026-11-01","fim":null,"eventoId":null,"organizadorId":null,
"sessoes":[{"sessaoId":12,"eventoId":1,"eventoTitulo":"Semana da FCI 2026","eventoCancelado":false,"organizadorSigla":"FCI","organizadorNome":"Faculdade de Computação e Informática","sessaoTitulo":"Oficina de Python para dados","tipo":"OFICINA","data":"2026-11-20","horaInicio":"14:00:00","horaFim":"17:00:00","espacoNome":"Lab. de Computação 3","espacoTipo":"FISICO","momento":"ENCERRADA","vagas":40,"inscritos":44,"confirmadasPresencial":40,"confirmadasOnline":0,"extras":3,"emEspera":12,"canceladas":1,"presentesPresencial":39,"presentesOnline":0,"presentes":39,"naoCompareceram":5,"inscritosEad":2,"taxaPresenca":89,"voluntarios":1,"certificados":40},
{"sessaoId":11,"eventoId":1,"eventoTitulo":"Semana da FCI 2026","eventoCancelado":false,"organizadorSigla":"FCI","organizadorNome":"Faculdade de Computação e Informática","sessaoTitulo":"Abertura: o futuro da computação","tipo":"PALESTRA","data":"2026-11-24","horaInicio":"19:00:00","horaFim":"21:00:00","espacoNome":"Auditório Ruy Barbosa","espacoTipo":"HIBRIDO","momento":"EM_ANDAMENTO","vagas":800,"inscritos":780,"confirmadasPresencial":662,"confirmadasOnline":118,"extras":0,"emEspera":0,"canceladas":3,"presentesPresencial":402,"presentesOnline":86,"presentes":488,"naoCompareceram":0,"inscritosEad":64,"taxaPresenca":null,"voluntarios":1,"certificados":0}],
"totais":{"vagas":840,"inscritos":824,"confirmadasPresencial":702,"confirmadasOnline":118,"extras":3,"emEspera":12,"canceladas":4,"presentesPresencial":441,"presentesOnline":86,"presentes":527,"naoCompareceram":5,"inscritosEad":66,"taxaPresenca":89,"voluntarios":2,"certificados":40}}
E
cat > gestao-relatorios-sessoes-1-participantes.json <<'E'
{"sessao":{"sessaoId":12,"eventoTitulo":"Semana da FCI 2026","sessaoTitulo":"Oficina de Python para dados","data":"2026-11-20","horaInicio":"14:00:00","horaFim":"17:00:00","espacoNome":"Lab. de Computação 3","inscritos":44,"confirmadasPresencial":40,"confirmadasOnline":0,"extras":3,"presentes":39,"naoCompareceram":5,"taxaPresenca":89,"voluntarios":1,"certificados":40},
"participantes":[{"inscricaoId":1,"nome":"Ana Silva Oliveira","email":"ana.oliveira@mackenzista.com.br","ra":"32145678","ead":true,"temConta":true,"status":"CONFIRMADA","modo":"PRESENCIAL","extra":false,"inscritoEm":"2026-11-03T14:02:00Z","entradaEm":"2026-11-20T16:58:00Z","saidaEm":"2026-11-20T20:01:00Z","metodo":"CARTAO","codigosInformados":0,"presente":true,"certificadoCodigo":"K7QM-2XPA-9RTD"},
{"inscricaoId":2,"nome":"Diego Prado","email":"diego@gmail.com","ra":"32411111","ead":false,"temConta":true,"status":"AUSENTE","modo":"PRESENCIAL","extra":false,"inscritoEm":"2026-11-05T09:15:00Z","entradaEm":null,"saidaEm":null,"metodo":null,"codigosInformados":0,"presente":false,"certificadoCodigo":null}],
"voluntarios":[{"nome":"Bruno Reis","ra":"32200417","funcao":"Monitor de porta","certificadoCodigo":"P3LW-8ZQA-1MCE"}]}
E
echo "$(ls | wc -l) arquivos em dev/mock"
