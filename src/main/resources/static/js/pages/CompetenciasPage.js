import { onMounted } from 'vue';
import { api } from '../api.js';
import { NIVEIS, absolute, duration, percent } from '../format.js';
import { useAsync } from '../useAsync.js';
import { integer, required, validate } from '../validation.js';
import Button from '../components/Button.js';
import ColaboradorSelect from '../components/ColaboradorSelect.js';
import DegradedBanner from '../components/DegradedBanner.js';
import EmptyState from '../components/EmptyState.js';
import ErrorState from '../components/ErrorState.js';
import FormField from '../components/FormField.js';
import PageHeader from '../components/PageHeader.js';
import Skeleton from '../components/Skeleton.js';
import { toast } from '../components/Toast.js';

const NOTAS = [
    { key: 'tecnica', label: 'Técnica' },
    { key: 'comunicacao', label: 'Comunicação' },
    { key: 'colaboracao', label: 'Colaboração' },
    { key: 'autonomia', label: 'Autonomia' }
];
const EMPTY = () => ({ anosExperiencia: '', tecnica: '', comunicacao: '', colaboracao: '', autonomia: '' });
const RULES = {
    colaborador: required,
    anosExperiencia: integer(0, 60),
    ...Object.fromEntries(NOTAS.map(n => [n.key, value => value ? '' : 'Escolha uma nota de 1 a 5.']))
};

export default {
    components: { Button, ColaboradorSelect, DegradedBanner, EmptyState, ErrorState, FormField, PageHeader, Skeleton },
    props: { query: Object },
    setup() {
        const people = useAsync(api.listarColaboradores);
        const current = useAsync(api.consultarCompetencia);
        onMounted(() => people.run());
        return { people, current, NOTAS, NIVEIS, absolute, duration, percent };
    },
    data: () => ({ selected: '', form: EMPTY(), errors: {}, failure: null, sending: false, elapsed: null }),
    computed: {
        items() { return this.people.data?.items; }
    },
    watch: {
        // Depois de um envio recusado, os erros acompanham o que é digitado.
        form: {
            deep: true,
            handler() { if (Object.keys(this.errors).length) this.errors = validate({ ...this.form, colaborador: this.selected }, RULES); }
        },
        items() {
            const id = this.query.get('colaborador');
            if (!this.selected && this.items.some(c => String(c.id) === id)) this.select(id);
        }
    },
    methods: {
        select(id) {
            Object.assign(this, { selected: id, form: EMPTY(), errors: {}, failure: null, elapsed: null });
            this.current.reset();
            this.current.run(id);
        },
        async submit() {
            if (this.sending) return;
            this.failure = null;
            this.errors = validate({ ...this.form, colaborador: this.selected }, RULES);
            if (Object.keys(this.errors).length) return;
            const { anosExperiencia, ...notas } = this.form;
            this.sending = true;
            const start = performance.now();
            try {
                const result = await api.avaliar(this.selected, { anosExperiencia: Number(anosExperiencia), notas });
                this.elapsed = performance.now() - start;
                this.current.reset();
                this.current.data = result;
                toast.success('Avaliação registrada.');
            } catch (e) {
                const entries = Object.entries(e.fields).map(([k, v]) => [k.replace('notas.', ''), v]);
                if (entries.length) this.errors = Object.fromEntries(entries);
                else this.failure = e;
            } finally {
                this.sending = false;
            }
        }
    },
    template: `
        <PageHeader title="Competências" description="Classificação do nível pelo modelo de ML, com as notas, a experiência e o XP atual.">
            <Button v-if="items?.length" variant="primary" type="submit" form="form-avaliacao" :loading="sending">Avaliar competência</Button>
        </PageHeader>
        <section v-if="people.error && !items" class="panel">
            <ErrorState :error="people.error" :loading="people.loading" @retry="people.run()" />
        </section>
        <section v-else-if="!items" class="panel panel-body"><Skeleton :lines="6" /></section>
        <section v-else-if="!items.length" class="panel">
            <EmptyState icon="Users" title="Nenhum colaborador para avaliar">
                Cadastre um colaborador antes de registrar uma avaliação.
                <template #action><a class="btn primary" href="#/colaboradores">Ir para Colaboradores</a></template>
            </EmptyState>
        </section>
        <div v-else class="split">
            <section class="panel">
                <div class="panel-head"><h2>Avaliação</h2></div>
                <form id="form-avaliacao" class="form panel-body" novalidate @submit.prevent="submit">
                    <p v-if="people.data.truncated" class="notice">Exibindo {{ items.length }} de {{ people.data.total }} colaboradores.</p>
                    <ColaboradorSelect :model-value="selected" :items="items" :error="errors.colaborador" :disabled="sending"
                                       @update:model-value="select" />
                    <FormField label="Anos de experiência" :error="errors.anosExperiencia" hint="De 0 a 60." v-slot="{ control }">
                        <input v-bind="control" v-model="form.anosExperiencia" class="input num" inputmode="numeric" autocomplete="off" :disabled="sending">
                    </FormField>
                    <fieldset v-for="n in NOTAS" :key="n.key" class="field" :disabled="sending"
                              :aria-describedby="errors[n.key] ? 'erro-' + n.key : null">
                        <legend>{{ n.label }}</legend>
                        <div class="rating" :class="{ invalid: errors[n.key] }">
                            <label v-for="v in 5" :key="v"><input v-model="form[n.key]" type="radio" :name="n.key" :value="v"><span class="num">{{ v }}</span></label>
                        </div>
                        <p v-if="errors[n.key]" :id="'erro-' + n.key" class="error-text">{{ errors[n.key] }}</p>
                    </fieldset>
                    <p class="small muted">Notas de 1 (iniciante) a 5 (referência na equipe).</p>
                    <button class="sr-only" type="submit" tabindex="-1" aria-hidden="true">Avaliar</button>
                </form>
            </section>
            <section class="panel" aria-live="polite">
                <div class="panel-head"><h2>Resultado</h2></div>
                <div v-if="sending || (current.loading && !current.data)" class="panel-body"><Skeleton :lines="5" /></div>
                <ErrorState v-else-if="failure" title="Não foi possível avaliar" :error="failure" @retry="submit" />
                <ErrorState v-else-if="current.error" :error="current.error" :loading="current.loading" @retry="current.run(selected)" />
                <div v-else-if="current.data" class="panel-body stack">
                    <DegradedBanner v-if="current.data.degraded">
                        Modo degradado: o serviço de ML não respondeu. O nível foi calculado pela regra de referência, sem confiança.
                    </DegradedBanner>
                    <div><p class="muted">Nível classificado</p><p class="level">{{ NIVEIS[current.data.nivel] }}</p></div>
                    <dl class="facts">
                        <dt>Confiança</dt><dd class="num">{{ current.data.confianca === null ? '—' : percent(current.data.confianca) }}</dd>
                        <dt>Versão do modelo</dt><dd><code>{{ current.data.modelVersion }}</code></dd>
                        <dt>Avaliado em</dt><dd class="num">{{ absolute(current.data.avaliadoEm) }}</dd>
                        <dt>Tempo de resposta</dt>
                        <dd class="num">
                            <template v-if="elapsed !== null">{{ duration(elapsed) }} <span class="muted">(navegador, inclui rede e gateway)</span></template>
                            <span v-else class="muted">Medido só em novas avaliações</span>
                        </dd>
                    </dl>
                </div>
                <EmptyState v-else-if="selected" icon="Gauge" title="Ainda sem avaliação">
                    Preencha as notas e os anos de experiência e selecione "Avaliar competência".
                </EmptyState>
                <EmptyState v-else icon="Gauge" title="Nenhum colaborador selecionado">
                    Escolha um colaborador para ver o nível atual ou registrar uma avaliação.
                </EmptyState>
            </section>
        </div>`
};
