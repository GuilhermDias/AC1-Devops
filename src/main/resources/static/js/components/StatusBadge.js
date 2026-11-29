import Icon from './Icon.js';

const STATUS = {
    PENDENTE: { label: 'Pendente', tone: 'pending', icon: 'Clock' },
    EM_ANDAMENTO: { label: 'Em andamento', tone: 'running', icon: 'RefreshCw' },
    CONCLUIDO: { label: 'Concluído', tone: 'success', icon: 'CircleCheck' },
    FALHOU: { label: 'Falhou', tone: 'danger', icon: 'CircleX' },
    DEGRADADO: { label: 'Modo degradado', tone: '', icon: 'TriangleAlert' }
};

export default {
    components: { Icon },
    props: { status: String },
    computed: { view() { return STATUS[this.status] ?? { label: this.status, tone: '', icon: 'CircleAlert' }; } },
    template: `<span class="badge" :class="view.tone"><Icon :name="view.icon" />{{ view.label }}</span>`
};
