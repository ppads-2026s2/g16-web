-- ============================================================
-- V4 — Organizadores e imagens (suporte ao front novo)
-- ============================================================
-- 1. Lista fixa de quem organiza os eventos (FCI, IAM...). O organizador do sistema só escolhe.
-- 2. Foto de capa de evento e de espaço: o arquivo fica no Supabase Storage; aqui só o endereço.
--
-- Tudo é opcional: eventos e espaços que já existem ficam sem organizador e sem imagem.

create table organizador (
    id     bigint generated always as identity primary key,
    sigla  varchar(20)  not null unique,
    nome   varchar(150) not null,
    ativo  boolean      not null default true,
    ordem  integer      not null default 0
);

insert into organizador (sigla, nome, ordem) values
    ('FCI',     'Faculdade de Computação e Informática',       1),
    ('FCI-EXT', 'Coordenação de Extensão da FCI',              2),
    ('IAM',     'Centro Mackenzie de Inteligência Artificial', 3),
    ('LAB-FCI', 'Laboratório de Pesquisa da FCI',              4);

alter table evento add column organizador_id bigint references organizador(id);
create index idx_evento_organizador on evento (organizador_id);

alter table evento add column imagem_url varchar(500);
alter table espaco add column imagem_url varchar(500);
