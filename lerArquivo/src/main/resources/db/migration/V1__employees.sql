CREATE SEQUENCE func_sequence START WITH 1 INCREMENT BY 50;

CREATE TABLE funcionario (
    id bigint PRIMARY KEY,
    cpf varchar(11) NOT NULL CONSTRAINT funcionario_cpf_key UNIQUE CHECK (cpf ~ '^[0-9]{11}$'),
    nome varchar(255) NOT NULL CHECK (btrim(nome) <> ''),
    telefone varchar(25) NOT NULL CHECK (btrim(telefone) <> ''),
    salario numeric(19,2) NOT NULL CHECK (salario >= 0 AND salario <> 'NaN'::numeric)
);
