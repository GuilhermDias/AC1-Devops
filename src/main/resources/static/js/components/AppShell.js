import Icon from './Icon.js';

export default {
    components: { Icon },
    props: { items: Array, current: String },
    methods: {
        // Botão em vez de âncora: um href="#conteudo" seria lido como rota.
        skip() { this.$refs.main.focus(); }
    },
    template: `
        <button class="btn skip" @click="skip">Ir para o conteúdo</button>
        <aside class="sidebar">
            <div class="brand" title="EDUCAI"><Icon name="GraduationCap" /><span class="label">EDUCAI</span></div>
            <nav class="nav" aria-label="Principal">
                <a v-for="item in items" :key="item.path" :href="'#' + item.path" :title="item.label"
                   :aria-current="item.path === current ? 'page' : null">
                    <Icon :name="item.icon" /><span class="label">{{ item.label }}</span>
                </a>
            </nav>
        </aside>
        <main ref="main" class="main" tabindex="-1"><slot /></main>`
};
