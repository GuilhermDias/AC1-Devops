import { onMounted } from 'vue';
import { api } from '../api.js';
import { useAsync } from '../useAsync.js';
import Button from '../components/Button.js';
import ColaboradorSelect from '../components/ColaboradorSelect.js';
import DegradedBanner from '../components/DegradedBanner.js';
import EmptyState from '../components/EmptyState.js';
import ErrorState from '../components/ErrorState.js';
import Icon from '../components/Icon.js';
import PageHeader from '../components/PageHeader.js';
import Skeleton from '../components/Skeleton.js';
import { toast } from '../components/Toast.js';

export default {
    components: { Button, ColaboradorSelect, DegradedBanner, EmptyState, ErrorState, Icon, PageHeader, Skeleton },
    props: { query: Object },
    setup() {
        const people = useAsync(api.listarColaboradores);
        const result = useAsync(api.recomendar);
        onMounted(() => people.run());
        return { people, result };
    },
    data: () => ({ selected: '', missing: '' }),
    computed: {
        items() { return this.people.data?.items; },
        name() { return this.items?.find(c => String(c.id) === this.selected)?.name; }
    },
    watch: {
        items() {
            const id = this.query.get('colaborador');
            if (!this.selected && this.items.some(c => String(c.id) === id)) this.select(id);
        }
    },
    beforeUnmount() { this.result.reset(); },
    methods: {
        select(id) {
            this.selected = id;
            this.missing = '';
            this.result.reset();
        },
        async generate() {
            if (this.result.loading) return;
            if (!this.selected) {
                this.missing = 'Escolha um colaborador.';
                return;
            }
            this.result.reset();
            await this.result.run(this.selected);
            if (this.result.data) toast.success(`Recomendação gerada para ${this.name}.`);
        }
    },
    template: `
        <PageHeader title="Recomendações" description="Cursos sugeridos a partir dos documentos institucionais, com as fontes usadas.">
            <Button v-if="items?.length" variant="primary" type="submit" form="form-recomendacao" :loading="result.loading">Gerar recomendação</Button>
        </PageHeader>
        <section v-if="people.error && !items" class="panel">
            <ErrorState :error="people.error" :loading="people.loading" @retry="people.run()" />
        </section>
        <section v-else-if="!items" class="panel panel-body"><Skeleton :lines="6" /></section>
        <section v-else-if="!items.length" class="panel">
            <EmptyState icon="Users" title="Nenhum colaborador cadastrado">
                Cadastre um colaborador para gerar recomendações de cursos.
                <template #action><a class="btn primary" href="#/colaboradores">Ir para Colaboradores</a></template>
            </EmptyState>
        </section>
        <div v-else class="stack">
            <form id="form-recomendacao" class="panel panel-body form select-panel" novalidate @submit.prevent="generate">
                <p v-if="people.data.truncated" class="notice">Exibindo {{ items.length }} de {{ people.data.total }} colaboradores.</p>
                <ColaboradorSelect :model-value="selected" :items="items" :error="missing" :disabled="result.loading"
                                   @update:model-value="select" />
            </form>
            <div class="stack" aria-live="polite">
                <section v-if="result.loading" class="panel panel-body stack">
                    <p class="muted">Consultando os documentos institucionais. Pode levar de alguns segundos a um minuto.</p>
                    <Skeleton :lines="6" />
                </section>
                <section v-else-if="result.error" class="panel">
                    <ErrorState title="Não foi possível gerar a recomendação" :error="result.error" @retry="generate" />
                </section>
                <template v-else-if="result.data">
                    <DegradedBanner v-if="result.data.degraded">
                        Modo degradado: a busca nos documentos está indisponível. A lista traz os cursos mais populares, sem fontes.
                    </DegradedBanner>
                    <section class="panel">
                        <div class="panel-head"><h2>Cursos recomendados para {{ name }}</h2></div>
                        <ul v-if="result.data.cursosRecomendados.length" class="rec-list">
                            <li v-for="c in result.data.cursosRecomendados" :key="c.courseId">
                                <Icon name="BookOpen" /><span>{{ c.title }}</span><code class="muted">{{ c.courseId }}</code>
                            </li>
                        </ul>
                        <EmptyState v-else icon="BookOpen" title="Nenhum curso recomendado">
                            Não há no catálogo um curso que corresponda ao perfil.
                            <template #action><a class="btn" href="#/cursos">Ver o catálogo</a></template>
                        </EmptyState>
                    </section>
                    <section v-if="result.data.justificativa" class="panel">
                        <div class="panel-head"><h2>Justificativa</h2></div>
                        <p class="panel-body prose">{{ result.data.justificativa }}</p>
                    </section>
                    <section v-if="result.data.fontes.length" class="panel">
                        <div class="panel-head"><h2>Fontes</h2><span class="small muted num">{{ result.data.fontes.length }}</span></div>
                        <div class="panel-body">
                            <figure v-for="(f, i) in result.data.fontes" :key="i" class="source">
                                <figcaption><Icon name="FileText" /><span class="num">[{{ i + 1 }}]</span> {{ f.documento }}</figcaption>
                                <blockquote class="prose muted">{{ f.trecho }}</blockquote>
                            </figure>
                        </div>
                    </section>
                </template>
                <section v-else class="panel">
                    <EmptyState icon="Lightbulb" :title="selected ? 'Pronto para gerar' : 'Nenhum colaborador selecionado'">
                        {{ selected ? 'Selecione "Gerar recomendação" para consultar os documentos.' : 'Escolha um colaborador para receber recomendações de cursos.' }}
                    </EmptyState>
                </section>
            </div>
        </div>`
};
