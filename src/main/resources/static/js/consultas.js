const filtro = document.querySelector('#formulario-filtro');
const tabela = document.querySelector('#tabela-consultas');
const paginacao = document.querySelector('#paginacao');
const modeloLinha = document.querySelector('#linha-consulta');
const tamanhoPagina = Number(paginacao.dataset.tamanho);

function rotulos(campo) {
    return new Map(Array.from(filtro.elements.namedItem(campo).options, opcao => [opcao.value, opcao.textContent]));
}

const pacientes = rotulos('pacienteId');
const profissionais = rotulos('medicoId');
const tipos = rotulos('tipo');
const situacoes = rotulos('situacao');
const prioridades = new Map(Array.from(document.querySelector('#rotulos-prioridades').content.children,
    elemento => [elemento.dataset.prioridade, elemento.textContent]));

function formatarDataHora(dataHora) {
    const [data, hora] = dataHora.split('T');
    return `${data.split('-').reverse().join('/')} ${hora.slice(0, 5)}`;
}

function criarLinha(consulta) {
    const linha = modeloLinha.content.firstElementChild.cloneNode(true);
    const campos = {
        dataHora: formatarDataHora(consulta.dataHora),
        paciente: pacientes.get(String(consulta.pacienteId)) ?? `Paciente #${consulta.pacienteId}`,
        profissional: profissionais.get(String(consulta.medicoId)) ?? `Médico #${consulta.medicoId}`,
        tipo: [tipos.get(consulta.tipo), prioridades.get(consulta.prioridade)].filter(Boolean).join(' · '),
        situacao: situacoes.get(consulta.situacao)
    };
    for (const elemento of linha.querySelectorAll('[data-campo]')) {
        elemento.textContent = campos[elemento.dataset.campo];
    }
    if (['CANCELADA', 'NAO_COMPARECEU'].includes(consulta.situacao)) {
        linha.querySelector('[data-campo="situacao"]').className = 'situacao-ocupado';
    }

    const id = encodeURIComponent(consulta.id);
    const editar = linha.querySelector('[data-acao="editar"]');
    const excluir = linha.querySelector('[data-acao="excluir"]');
    if (['AGENDADA', 'CONFIRMADA'].includes(consulta.situacao)) {
        editar.href = `${filtro.action}/editar/${id}#nova-consulta`;
    } else {
        editar.remove();
    }
    if (['EM_ATENDIMENTO', 'CONCLUIDA'].includes(consulta.situacao)) {
        excluir.remove();
    } else {
        excluir.action = `${filtro.action}/${id}/excluir`;
        excluir.dataset.api = `${tabela.dataset.api}/${id}`;
    }
    linha.querySelector('[data-acao="atendimento"]').href = `${filtro.action}/atendimento/${id}#atendimento`;
    return linha;
}

function atualizarLink(id, pagina, habilitado, filtros) {
    const anterior = document.getElementById(id);
    const controle = document.createElement(habilitado ? 'a' : 'button');
    controle.id = id;
    controle.className = habilitado ? 'botao secundario' : 'secundario';
    controle.textContent = anterior.textContent;
    if (habilitado) {
        const url = new URL(filtro.action);
        url.search = filtros.toString();
        url.searchParams.set('pagina', pagina);
        controle.href = url;
    } else {
        controle.type = 'button';
        controle.disabled = true;
    }
    anterior.replaceWith(controle);
}

async function carregarConsultas() {
    const filtros = new URLSearchParams(Array.from(new FormData(filtro)).filter(([, valor]) => valor !== ''));
    const resposta = await fetch(`${tabela.dataset.api}?${filtros}`, { headers: { Accept: 'application/json' } });
    if (!resposta.ok) {
        const falha = await resposta.json().catch(() => ({}));
        throw new Error(falha.mensagem || 'Não foi possível atualizar a lista de consultas.');
    }
    const consultas = await resposta.json();
    const ultima = Math.max(0, Math.ceil(consultas.length / tamanhoPagina) - 1);
    const pagina = Math.min(Number(paginacao.dataset.pagina), ultima);
    const inicio = pagina * tamanhoPagina;
    const fim = Math.min(inicio + tamanhoPagina, consultas.length);
    tabela.tBodies[0].replaceChildren(...consultas.slice(inicio, fim).map(criarLinha));
    document.querySelector('#resumo-resultados').textContent = consultas.length === 0
        ? 'Nenhuma consulta encontrada.' : `Exibindo ${inicio + 1} a ${fim} de ${consultas.length} consultas`;

    atualizarLink('botao-anterior', pagina - 1, pagina > 0, filtros);
    atualizarLink('botao-proximo', pagina + 1, pagina < ultima, filtros);
}

carregarConsultas().catch(() => {
    const aviso = document.querySelector('#resumo-resultados');
    aviso.append(' Não foi possível atualizar a lista pela API.');
});
