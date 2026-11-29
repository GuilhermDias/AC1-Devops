import { onMounted } from 'vue';
import { api } from '../api.js';
import { FAIXAS, NIVEIS, absolute, percent } from '../format.js';
import { useAsync } from '../useAsync.js';
import { email, text, validate } from '../validation.js';
import Button from '../components/Button.js';
import DataTable from '../components/DataTable.js';
import Drawer from '../components/Drawer.js';
import EmptyState from '../components/EmptyState.js';
import ErrorState from '../components/ErrorState.js';
import FormField from '../components/FormField.js';
import PageHeader from '../components/PageHeader.js';
import Skeleton from '../components/Skeleton.js';
import StatusBadge from '../components/StatusBadge.js';
import { toast } from '../components/Toast.js';

const EMPTY = () => ({ name: '', email: '', cargo: '', area: '' });
const RULES = { name: text(255), email, cargo: text(100), area: text(100) };

export default {
    components: { Button, DataTable, Drawer, EmptyState, ErrorState, FormField, PageHeader, Skeleton, StatusBadge },
    setup() {
        const list = useAsync(api.listarColaboradores);
        const competencia = useAsync(api.consultarCompetencia);
        onMounted(() => list.run());
        return { list, competencia, FAIXAS, NIVEIS, absolute, percent };
    },
    data: () => ({
        columns: [
            { key: 'name', label: 'Nome', sortable: true },
            { key: 'email', label: 'E-mail', sortable: true },
            { key: 'cargo', label: 'Cargo', sortable: true },
            { key: 'area', label: 'Área', sortable: true }
        ],
        fields: [
            { key: 'name', label: 'Nome', type: 'text' },
            { key: 'email', label: 'E-mail', type: 'email' },
            { key: 'cargo', label: 'Cargo', type: 'text' },
            { key: 'area', label: 'Área', type: 'text' }
        ],
        selected: null,
        creating: false,
        form: EMPTY(),
        errors: {},
        failure: '',
        sending: false
    }),
    computed: {
        dirty() { return Object.values(this.form).some(Boolean); }
    },
    watch: {
        // Depois de um envio recusado, os erros acompanham o que é digitado.
        form: {
            deep: true,
            handler() { if (Object.keys(this.errors).length) this.errors = validate(this.form, RULES); }
        }
    },
    methods: {
        open(colaborador) {
            this.selected = colaborador;
            this.competencia.reset();
            this.competencia.run(colaborador.id);
        },
        startCreate() {
            Object.assign(this, { form: EMPTY(), errors: {}, failure: '', creating: true });
        },
        async save() {
            if (this.sending) return;
            this.failure = '';
            this.errors = validate(this.form, RULES);
            if (Object.keys(this.errors).length) return;
            this.sending = true;
            try {
                const created = await api.criarColaborador(this.form);
                this.creating = false;
                toast.success(`${created.name} foi cadastrado.`);
                this.list.run();
            } catch (e) {
                if (e.status === 409) this.errors = { email: 'Este e-mail já está cadastrado.' };
                else if (Object.keys(e.fields).length) this.errors = e.fields;
                else this.failure = e.message;
            } finally {
                this.sending = false;
            }
        }
    },
    template: `
        <div class="stack">
            <PageHeader title="Colaboradores" description="Pessoas cadastradas e o nível de competência de cada uma.">
                <Button variant="primary" icon="Plus" @click="startCreate">Novo colaborador</Button>
            </PageHeader>
            <ErrorState v-if="list.error && list.data" inline title="A lista pode estar desatualizada"
                        :error="list.error" :loading="list.loading" @retry="list.run()" />
            <p v-if="list.data?.truncated" class="notice">
                Exibindo os primeiros {{ list.data.items.length }} de {{ list.data.total }} colaboradores. A busca e a ordenação valem só para eles.
            </p>
            <DataTable caption="Colaboradores" :columns="columns" :rows="list.data?.items" row-key="id" search-label="Buscar colaborador"
                       :loading="list.loading" :error="list.error" @retry="list.run()">
                <template #cell-name="{ row }"><button class="link" @click="open(row)">{{ row.name }}</button></template>
                <template #empty>
                    <EmptyState icon="Users" title="Nenhum colaborador cadastrado">
                        Cadastre o primeiro colaborador para avaliar competências e recomendar cursos.
                        <template #action><Button variant="primary" icon="Plus" @click="startCreate">Novo colaborador</Button></template>
                    </EmptyState>
                </template>
            </DataTable>
        </div>

        <Drawer v-if="creating" title="Novo colaborador" :dirty="dirty" :busy="sending" @close="creating = false">
            <form id="form-colaborador" class="form" novalidate @submit.prevent="save">
                <p v-if="failure" class="notice danger" role="alert">{{ failure }}</p>
                <FormField v-for="(f, i) in fields" :key="f.key" :label="f.label" :error="errors[f.key]" v-slot="{ control }">
                    <input v-bind="control" v-model="form[f.key]" class="input" :type="f.type" autocomplete="off" :autofocus="i === 0">
                </FormField>
            </form>
            <template #footer="{ close }">
                <Button :disabled="sending" @click="close">Cancelar</Button>
                <Button variant="primary" type="submit" form="form-colaborador" :loading="sending">Cadastrar</Button>
            </template>
        </Drawer>

        <Drawer v-if="selected" :title="selected.name" @close="selected = null">
            <div class="stack">
                <dl class="facts">
                    <dt>E-mail</dt><dd>{{ selected.email || '—' }}</dd>
                    <dt>Cargo</dt><dd>{{ selected.cargo || '—' }}</dd>
                    <dt>Área</dt><dd>{{ selected.area || '—' }}</dd>
                    <dt>XP</dt><dd class="num">{{ selected.xpTotal.toLocaleString('pt-BR') }} ({{ FAIXAS[selected.level] }})</dd>
                </dl>
                <section class="panel">
                    <div class="panel-head">
                        <h3>Competência atual</h3>
                        <StatusBadge v-if="competencia.data?.degraded" status="DEGRADADO" />
                    </div>
                    <div v-if="competencia.data" class="panel-body">
                        <p class="level">{{ NIVEIS[competencia.data.nivel] }}</p>
                        <dl class="facts">
                            <template v-if="competencia.data.confianca !== null">
                                <dt>Confiança</dt><dd class="num">{{ percent(competencia.data.confianca) }}</dd>
                            </template>
                            <dt>Versão do modelo</dt><dd><code>{{ competencia.data.modelVersion }}</code></dd>
                            <dt>Avaliado em</dt><dd class="num">{{ absolute(competencia.data.avaliadoEm) }}</dd>
                        </dl>
                    </div>
                    <div v-else-if="competencia.loading" class="panel-body"><Skeleton :lines="3" /></div>
                    <ErrorState v-else-if="competencia.error" :error="competencia.error" @retry="competencia.run(selected.id)" />
                    <EmptyState v-else icon="Gauge" title="Ainda sem avaliação">
                        Avalie a competência para classificar o nível.
                        <template #action><a class="btn" :href="'#/competencias?colaborador=' + selected.id">Avaliar competência</a></template>
                    </EmptyState>
                </section>
            </div>
            <template #footer>
                <a class="btn" :href="'#/competencias?colaborador=' + selected.id">Avaliar</a>
                <a class="btn primary" :href="'#/recomendacoes?colaborador=' + selected.id">Recomendar cursos</a>
            </template>
        </Drawer>`
};
