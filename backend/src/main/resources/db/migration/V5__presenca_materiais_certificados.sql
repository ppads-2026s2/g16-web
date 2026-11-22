-- Sprint 4: presença na porta (cartão/RA), extras, participação online, tolerância de atraso,
-- materiais das sessões, voluntários, certificados e relatórios.
--
-- Observação sobre o enum status_inscricao: o valor novo 'AUSENTE' é acrescentado aqui, mas o
-- PostgreSQL não deixa usar um valor de enum na mesma transação em que ele foi criado. Por isso
-- nenhuma instrução deste arquivo cita 'AUSENTE'.

-- ---------------------------------------------------------------------------
-- Usuário: RA (matrícula do cartão) e modalidade do aluno
-- ---------------------------------------------------------------------------
create type modalidade_aluno as enum ('PRESENCIAL', 'EAD');

alter table usuario add column ra varchar(20);
alter table usuario add column modalidade modalidade_aluno not null default 'PRESENCIAL';

create unique index uk_usuario_ra on usuario (ra) where ra is not null;

-- ---------------------------------------------------------------------------
-- Inscrição: modo (presencial/online), presença e "não compareceu"
-- ---------------------------------------------------------------------------
alter type status_inscricao add value if not exists 'AUSENTE';

create type modo_participacao as enum ('PRESENCIAL', 'ONLINE');
create type metodo_presenca as enum ('CARTAO', 'MANUAL', 'CODIGO_ONLINE');

alter table inscricao add column modo modo_participacao not null default 'PRESENCIAL';
-- Extra sem conta registrado pelo RA do cartão (o e-mail passa a ser opcional nesse caso).
alter table inscricao add column ra_externo varchar(20);
alter table inscricao add column entrada_em timestamptz;
alter table inscricao add column saida_em timestamptz;
alter table inscricao add column presenca_metodo metodo_presenca;
alter table inscricao add column presenca_registrada_por_id bigint references usuario(id);
-- Quando a vaga foi liberada por não comparecimento (tolerância de atraso).
alter table inscricao add column ausente_em timestamptz;
-- Participação online: quantos códigos diferentes, mostrados na transmissão, a pessoa digitou.
alter table inscricao add column codigos_informados integer not null default 0;

alter table inscricao drop constraint chk_inscricao_identifica_participante;
alter table inscricao add constraint chk_inscricao_identifica_participante
    check (usuario_id is not null
           or (nome_externo is not null and (email_externo is not null or ra_externo is not null)));

alter table inscricao add constraint chk_inscricao_saida_depois_da_entrada
    check (saida_em is null or (entrada_em is not null and saida_em >= entrada_em));

create unique index uk_inscricao_ativa_ra_externo
    on inscricao (sessao_id, ra_externo)
    where status <> 'CANCELADA' and ra_externo is not null;

-- ---------------------------------------------------------------------------
-- Sessão: tolerância de atraso, carga horária do certificado e códigos online
-- ---------------------------------------------------------------------------
alter table sessao add column tolerancia_ativa boolean not null default false;
alter table sessao add column tolerancia_minutos integer;
alter table sessao add column vagas_liberadas_em timestamptz;
alter table sessao add column carga_horaria numeric(5, 1);
alter table sessao add column codigos_exigidos integer not null default 1;

alter table sessao add constraint chk_sessao_tolerancia
    check (not tolerancia_ativa or (tolerancia_minutos is not null and tolerancia_minutos between 1 and 240));
alter table sessao add constraint chk_sessao_carga_horaria
    check (carga_horaria is null or (carga_horaria > 0 and carga_horaria <= 999));
alter table sessao add constraint chk_sessao_codigos_exigidos
    check (codigos_exigidos between 1 and 10);

-- ---------------------------------------------------------------------------
-- Códigos de presença online (mostrados na live do YouTube / TV Mackenzie)
-- ---------------------------------------------------------------------------
create table codigo_presenca (
    id              bigint generated always as identity primary key,
    sessao_id       bigint not null references sessao(id) on delete cascade,
    codigo          varchar(8) not null,
    valido_de       timestamptz not null,
    valido_ate      timestamptz not null,
    criado_por_id   bigint references usuario(id),
    criado_em       timestamptz not null default now(),

    constraint chk_codigo_presenca_validade check (valido_ate > valido_de)
);

create unique index uk_codigo_presenca_sessao on codigo_presenca (sessao_id, codigo);

create table presenca_codigo (
    id              bigint generated always as identity primary key,
    inscricao_id    bigint not null references inscricao(id) on delete cascade,
    codigo_id       bigint not null references codigo_presenca(id) on delete cascade,
    informado_em    timestamptz not null default now(),

    constraint uk_presenca_codigo unique (inscricao_id, codigo_id)
);

-- ---------------------------------------------------------------------------
-- Materiais da sessão (bucket privado do Supabase Storage; só organizadores veem)
-- ---------------------------------------------------------------------------
create type tipo_material as enum ('FOTO', 'PDF', 'PPTX', 'NOTA');

create table material (
    id              bigint generated always as identity primary key,
    sessao_id       bigint not null references sessao(id) on delete cascade,
    tipo            tipo_material not null,
    titulo          varchar(200),
    nome_original   varchar(255),
    caminho         varchar(300),
    content_type    varchar(120),
    tamanho_bytes   bigint,
    anotacoes       text,
    enviado_por_id  bigint references usuario(id),
    enviado_em      timestamptz not null default now(),

    constraint chk_material_conteudo check (
        (tipo = 'NOTA' and caminho is null and anotacoes is not null)
        or (tipo <> 'NOTA' and caminho is not null))
);

create index idx_material_sessao on material (sessao_id, enviado_em);

-- ---------------------------------------------------------------------------
-- Voluntários da sessão (recebem certificado de voluntário)
-- ---------------------------------------------------------------------------
create table voluntario_sessao (
    id              bigint generated always as identity primary key,
    sessao_id       bigint not null references sessao(id) on delete cascade,
    usuario_id      bigint not null references usuario(id),
    funcao          varchar(100),
    marcado_por_id  bigint references usuario(id),
    marcado_em      timestamptz not null default now(),

    constraint uk_voluntario_sessao unique (sessao_id, usuario_id)
);

-- ---------------------------------------------------------------------------
-- Certificados. Os dados impressos são copiados na emissão: o certificado continua
-- válido (e igual) mesmo que depois alguém mude o título da sessão ou o nome da conta.
-- ---------------------------------------------------------------------------
create type tipo_certificado as enum ('PARTICIPANTE', 'VOLUNTARIO');

create table certificado (
    id                  bigint generated always as identity primary key,
    codigo              varchar(20) not null,
    tipo                tipo_certificado not null,
    sessao_id           bigint references sessao(id) on delete set null,
    inscricao_id        bigint references inscricao(id) on delete set null,
    usuario_id          bigint references usuario(id),
    nome_participante   varchar(150) not null,
    ra                  varchar(20),
    email               varchar(254),
    evento_titulo       varchar(200) not null,
    sessao_titulo       varchar(200) not null,
    data_sessao         date not null,
    carga_horaria       numeric(5, 1) not null,
    modo                modo_participacao,
    funcao              varchar(100),
    emitido_em          timestamptz not null default now(),
    emitido_por_id      bigint references usuario(id)
);

create unique index uk_certificado_codigo on certificado (codigo);
create unique index uk_certificado_participante on certificado (inscricao_id)
    where tipo = 'PARTICIPANTE' and inscricao_id is not null;
create unique index uk_certificado_voluntario on certificado (sessao_id, usuario_id)
    where tipo = 'VOLUNTARIO' and sessao_id is not null;
create index idx_certificado_usuario on certificado (usuario_id);
create index idx_certificado_sessao on certificado (sessao_id);
