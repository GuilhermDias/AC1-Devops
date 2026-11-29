// Porta única de entrada: o front nunca chama o Core direto (ADR-008).
const BASE_URL = 'http://localhost:8081/api';
const TIMEOUT_MS = 15_000;
// O Core espera até 60 s por chamada ao Ollama, e o RAG faz duas (embedding e chat).
const RAG_TIMEOUT_MS = 130_000;
const PAGE_SIZE = 100;
const MAX_PAGES = 10;

export class ApiError extends Error {
    constructor(message, { status = 0, fields = {} } = {}) {
        super(message);
        this.status = status;
        this.fields = fields;
    }
}

const STATUS_MESSAGES = {
    400: 'Os dados enviados são inválidos. Revise os campos e tente de novo.',
    404: 'O registro não foi encontrado. Ele pode ter sido removido.',
    409: 'Já existe um registro com esses dados.',
    502: 'O gateway não conseguiu falar com a aplicação.',
    503: 'O serviço está indisponível no momento. Aguarde alguns segundos.',
    504: 'A aplicação demorou demais para responder ao gateway.'
};

// O Core responde sem acentos.
const FIELD_MESSAGES = {
    'obrigatorio': 'Campo obrigatório.',
    'e-mail invalido': 'Informe um e-mail válido.',
    'caractere invalido': 'Há um caractere inválido.',
    'deve ser um numero inteiro': 'Informe um número inteiro.'
};

const translateFields = errors => Object.fromEntries(Object.entries(errors ?? {})
    .map(([field, message]) => [field, message.split('; ').map(m => FIELD_MESSAGES[m] ?? m).join(' ')]));

const parse = text => {
    try {
        return text ? JSON.parse(text) : null;
    } catch {
        return undefined;
    }
};

async function request(method, path, { body, timeout = TIMEOUT_MS } = {}) {
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), timeout);
    let response;
    let text;
    try {
        response = await fetch(BASE_URL + path, {
            method,
            signal: controller.signal,
            headers: body ? { 'Content-Type': 'application/json' } : {},
            body: body && JSON.stringify(body)
        });
        text = await response.text();
    } catch {
        if (!controller.signal.aborted) {
            throw new ApiError('Não foi possível conectar ao gateway (localhost:8081). Verifique se os serviços estão no ar.');
        }
        const seconds = timeout / 1000;
        // Sem nova tentativa automática: um POST sem resposta pode ter sido processado.
        throw new ApiError(method === 'GET'
            ? `O servidor não respondeu em ${seconds} segundos.`
            : `O servidor não respondeu em ${seconds} segundos. A operação pode ter sido registrada: confira antes de repetir.`);
    } finally {
        clearTimeout(timer);
    }
    const data = parse(text);
    if (!response.ok) {
        throw new ApiError(STATUS_MESSAGES[response.status] ?? `Ocorreu um erro inesperado no servidor (código ${response.status}).`,
            { status: response.status, fields: translateFields(data?.errors) });
    }
    if (data === undefined) {
        throw new ApiError('O servidor devolveu uma resposta que não foi possível ler.');
    }
    return data;
}

const get = path => request('GET', path);

export const api = {
    /** A API só pagina, sem busca nem ordenação: até 1.000 colaboradores são trazidos para a tela. */
    async listarColaboradores() {
        const items = [];
        let page = 0;
        let result;
        do {
            result = await get(`/colaboradores?size=${PAGE_SIZE}&page=${page++}`);
            items.push(...result.items);
        } while (page < result.totalPages && page < MAX_PAGES);
        return { items, total: result.totalElements, truncated: items.length < result.totalElements };
    },
    criarColaborador: body => request('POST', '/colaboradores', { body }),

    listarCursos: () => get('/cursos'),
    criarCurso: body => request('POST', '/cursos', { body }),
    atualizarCurso: (id, body) => request('PUT', '/cursos/' + encodeURIComponent(id), { body }),

    /** Devolve null para quem ainda não foi avaliado (404). */
    async consultarCompetencia(id) {
        try {
            return await get(`/colaboradores/${id}/competencia`);
        } catch (e) {
            if (e.status === 404) return null;
            throw e;
        }
    },
    avaliar: (id, body) => request('POST', `/colaboradores/${id}/avaliacoes`, { body }),

    recomendar: id => request('POST', `/colaboradores/${id}/recomendacoes-rag`, { timeout: RAG_TIMEOUT_MS }),

    listarTreinamentos: () => get('/modelos/treinamentos'),
    solicitarTreinamento: () => request('POST', '/modelos/treinamentos')
};
