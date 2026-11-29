import { computed, createApp, nextTick, ref } from 'vue';
import AppShell from './components/AppShell.js';
import EmptyState from './components/EmptyState.js';
import Toast from './components/Toast.js';
import ColaboradoresPage from './pages/ColaboradoresPage.js';
import CursosPage from './pages/CursosPage.js';
import CompetenciasPage from './pages/CompetenciasPage.js';
import RecomendacoesPage from './pages/RecomendacoesPage.js';
import TreinamentosPage from './pages/TreinamentosPage.js';

const PAGES = [
    { path: '/colaboradores', label: 'Colaboradores', icon: 'Users', component: ColaboradoresPage },
    { path: '/cursos', label: 'Cursos', icon: 'BookOpen', component: CursosPage },
    { path: '/competencias', label: 'Competências', icon: 'Gauge', component: CompetenciasPage },
    { path: '/recomendacoes', label: 'Recomendações', icon: 'Lightbulb', component: RecomendacoesPage },
    { path: '/treinamentos', label: 'Treinamentos', icon: 'Cpu', component: TreinamentosPage }
];

const parseHash = () => {
    const [path, query] = (location.hash.slice(1) || '/colaboradores').split('?');
    return { path, query: new URLSearchParams(query) };
};

const App = {
    components: { AppShell, EmptyState, Toast },
    setup() {
        const route = ref(parseHash());
        const page = computed(() => PAGES.find(p => p.path === route.value.path));
        const updateTitle = () => { document.title = (page.value?.label ?? 'Página não encontrada') + ' · EDUCAI'; };
        window.addEventListener('hashchange', async () => {
            route.value = parseHash();
            updateTitle();
            await nextTick();
            window.scrollTo(0, 0);
            document.querySelector('h1')?.focus();
        });
        updateTitle();
        return { pages: PAGES, route, page };
    },
    template: `
        <AppShell :items="pages" :current="route.path">
            <component v-if="page" :is="page.component" :key="page.path" :query="route.query" />
            <EmptyState v-else title="Página não encontrada">
                O endereço não corresponde a nenhuma página.
                <template #action><a class="btn" href="#/colaboradores">Ir para Colaboradores</a></template>
            </EmptyState>
        </AppShell>
        <Toast />`
};

createApp(App).mount('#app');
