'use strict';

const filtro = document.querySelector('#formulario-filtro');
const cadastro = document.querySelector('#formulario-paciente');
const lista = document.querySelector('#lista-pacientes');
const resumo = document.querySelector('#resumo-resultados');
const aviso = document.querySelector('#mensagem');
const secaoHistorico = document.querySelector('#historico-paciente');
const listaHistorico = document.querySelector('#lista-historico');
const tituloHistorico = document.querySelector('#titulo-historico');
const tituloCadastro = document.querySelector('#titulo-cadastro');
let pacientes = [];

function mensagem(texto, erro = false) {
    aviso.textContent = texto;
    aviso.setAttribute('role', erro ? 'alert' : 'status');
}

async function api(caminho = '', metodo = 'GET', dados) {
    const resposta = await fetch('/pacientes' + caminho, {
        method: metodo,
        headers: { 'Content-Type': 'application/json', Accept: 'application/json' },
        body: dados === undefined ? undefined : JSON.stringify(dados)
    });
    if (!resposta.ok) {
        const erro = await resposta.json().catch(() => ({}));
        throw new Error(erro.mensagem || 'Não foi possível concluir a operação.');
    }
    return resposta.status === 204 ? null : resposta.json();
}

function executar(acao) {
    return acao().catch(erro => mensagem(erro.message, true));
}

function elemento(tag, texto) {
    const novo = document.createElement(tag);
    novo.textContent = texto;
    return novo;
}

function formatarData(valor) {
    return valor ? valor.split('-').reverse().join('/') : '—';
}

function formatarDataHora(valor) {
    if (!valor) return '—';
    const [data, hora] = valor.split('T');
    return `${formatarData(data)} ${hora.slice(0, 5)}`;
}

function situacao(consulta) {
    const descricoes = {
        AGENDADA: 'Agendada',
        CONFIRMADA: 'Confirmada',
        EM_ATENDIMENTO: 'Em atendimento',
        CONCLUIDA: 'Concluída',
        CANCELADA: 'Cancelada',
        NAO_COMPARECEU: 'Não compareceu'
    };
    return descricoes[consulta.situacao] ?? consulta.situacao;
}

function preencherCabecalho(paciente) {
    const texto = `${paciente.nome} — ${pacientes.length} paciente(s) encontrado(s)`;
    resumo.textContent = texto;
}

async function listar() {
    const parametros = new URLSearchParams();
    for (const campo of ['nome', 'cpf', 'cidade', 'ordem']) {
        const valor = filtro.elements[campo].value.trim();
        if (valor) parametros.set(campo, valor);
    }
    pacientes = await api('?' + parametros);
    desenhar();
}

function desenhar() {
    lista.replaceChildren();
    resumo.textContent = `${pacientes.length} paciente(s) encontrado(s)`;
    if (!pacientes.length) {
        const linha = document.createElement('tr');
        const celula = elemento('td', 'Nenhum paciente encontrado.');
        celula.colSpan = 6;
        linha.append(celula);
        lista.append(linha);
        return;
    }
    for (const paciente of pacientes) {
        const linha = document.createElement('tr');
        for (const texto of [
            paciente.nome ?? '—',
            paciente.cpf ?? '—',
            formatarData(paciente.dataNascimento),
            paciente.telefone ?? '—',
            paciente.cidade ?? '—'
        ]) {
            linha.append(elemento('td', texto));
        }
        const acoes = document.createElement('td');
        const historico = elemento('button', 'Histórico');
        historico.type = 'button';
        historico.className = 'secundario';
        historico.addEventListener('click', () => executar(() => detalharHistorico(paciente)));
        const editar = elemento('button', 'Editar');
        editar.type = 'button';
        editar.className = 'secundario';
        editar.addEventListener('click', () => preencher(paciente));
        const excluir = elemento('button', 'Excluir');
        excluir.type = 'button';
        excluir.className = 'secundario';
        excluir.addEventListener('click', () => executar(async () => {
            if (!window.confirm(`Excluir ${paciente.nome}?`)) return;
            await api('/' + paciente.id, 'DELETE');
            if (cadastro.elements.id.value === String(paciente.id)) resetarFormulario();
            await listar();
            mensagem('Paciente excluído.');
        }));
        acoes.append(historico, document.createTextNode(' '), editar, document.createTextNode(' '), excluir);
        linha.append(acoes);
        lista.append(linha);
    }
}

const campos = ['id', 'nome', 'cpf', 'dataNascimento', 'telefone', 'email',
    'logradouro', 'numero', 'bairro', 'cidade', 'uf', 'cep'];

function preencher(paciente) {
    for (const campo of campos) {
        cadastro.elements[campo].value = paciente[campo] ?? '';
    }
    tituloCadastro.textContent = 'Editar paciente';
    document.getElementById('novo-paciente').scrollIntoView({ behavior: 'smooth' });
    cadastro.elements.nome.focus();
}

function resetarFormulario() {
    cadastro.reset();
    cadastro.elements.id.value = '';
    tituloCadastro.textContent = 'Cadastrar paciente';
}

async function detalharHistorico(paciente) {
    const consultas = await api(`/${paciente.id}/consultas`);
    tituloHistorico.textContent = `Histórico de ${paciente.nome}`;
    listaHistorico.replaceChildren();
    if (!consultas.length) {
        listaHistorico.append(elemento('li', 'Nenhuma consulta registrada.'));
    } else {
        for (const consulta of consultas) {
            listaHistorico.append(elemento('li',
                `${formatarDataHora(consulta.dataHora)} — ${consulta.tipo}: ${consulta.motivo} (${situacao(consulta)}). ${consulta.observacoes || ''}`));
        }
    }
    secaoHistorico.hidden = false;
    secaoHistorico.scrollIntoView({ behavior: 'smooth' });
}

cadastro.addEventListener('submit', evento => {
    evento.preventDefault();
    executar(async () => {
        const dados = Object.fromEntries(new FormData(cadastro));
        const id = dados.id;
        delete dados.id;
        for (const campo of ['cpf', 'telefone', 'email', 'logradouro', 'numero', 'bairro',
            'cidade', 'uf', 'cep', 'dataNascimento']) {
            if (dados[campo] === '') delete dados[campo];
        }
        await api(id ? '/' + id : '', id ? 'PUT' : 'POST', dados);
        resetarFormulario();
        await listar();
        mensagem('Paciente salvo.');
    });
});
cadastro.addEventListener('reset', () => setTimeout(resetarFormulario, 0));

filtro.addEventListener('submit', evento => {
    evento.preventDefault();
    executar(listar);
});
filtro.addEventListener('reset', () => setTimeout(() => executar(listar), 0));

executar(listar);
