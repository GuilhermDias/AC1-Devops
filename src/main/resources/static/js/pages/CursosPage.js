import { onMounted } from 'vue';
import { api } from '../api.js';
import { useAsync } from '../useAsync.js';
import { courseId, integer, text, validate } from '../validation.js';
import Button from '../components/Button.js';
import DataTable from '../components/DataTable.js';
import Drawer from '../components/Drawer.js';
import EmptyState from '../components/EmptyState.js';
import ErrorState from '../components/ErrorState.js';
import FormField from '../components/FormField.js';
import PageHeader from '../components/PageHeader.js';
import { toast } from '../components/Toast.js';

const RULES = { courseId, title: text(150), xpReward: integer(1, 10000) };

export default {
    components: { Button, DataTable, Drawer, EmptyState, ErrorState, FormField, PageHeader },
    setup() {
        const list = useAsync(api.listarCursos);
        onMounted(() => list.run());
        return { list };
    },
    data: () => ({
        columns: [
            { key: 'title', label: 'Título', sortable: true },
            { key: 'courseId', label: 'Identificador', sortable: true },
            { key: 'xpReward', label: 'XP', sortable: true, align: 'right' },
            { key: 'actions', label: 'Ações', hideLabel: true, align: 'right', value: () => '' }
        ],
        form: null,
        original: null,
        errors: {},
        failure: '',
        sending: false
    }),
    computed: {
        editing() { return Boolean(this.original.courseId); },
        dirty() { return Object.keys(this.form).some(k => this.form[k] !== this.original[k]); }
    },
    watch: {
        // Depois de um envio recusado, os erros acompanham o que é digitado.
        form: {
            deep: true,
            handler() { if (this.form && Object.keys(this.errors).length) this.errors = validate(this.form, RULES); }
        }
    },
    methods: {
        open(course = { courseId: '', title: '', xpReward: '' }) {
            this.original = { ...course, xpReward: String(course.xpReward) };
            this.form = { ...this.original };
            this.errors = {};
            this.failure = '';
        },
        async save() {
            if (this.sending) return;
            this.failure = '';
            this.errors = validate(this.form, RULES);
            if (Object.keys(this.errors).length) return;
            const { courseId: id, title } = this.form;
            const data = { title, xpReward: Number(this.form.xpReward) };
            this.sending = true;
            try {
                const saved = this.editing ? await api.atualizarCurso(id, data) : await api.criarCurso({ courseId: id, ...data });
                toast.success(`Curso "${saved.title}" ${this.editing ? 'atualizado' : 'cadastrado'}.`);
                this.form = null;
                this.list.run();
            } catch (e) {
                if (e.status === 409) this.errors = { courseId: 'Já existe um curso com este identificador.' };
                else if (Object.keys(e.fields).length) this.errors = e.fields;
                else this.failure = e.message;
            } finally {
                this.sending = false;
            }
        }
    },
    template: `
        <div class="stack">
            <PageHeader title="Cursos" description="Catálogo usado nas recomendações e o XP que cada curso concede.">
                <Button variant="primary" icon="Plus" @click="open()">Novo curso</Button>
            </PageHeader>
            <ErrorState v-if="list.error && list.data" inline title="A lista pode estar desatualizada"
                        :error="list.error" :loading="list.loading" @retry="list.run()" />
            <DataTable caption="Cursos" :columns="columns" :rows="list.data" row-key="courseId" search-label="Buscar curso"
                       :loading="list.loading" :error="list.error" @retry="list.run()">
                <template #cell-title="{ row }"><button class="link" @click="open(row)">{{ row.title }}</button></template>
                <template #cell-courseId="{ row }"><code>{{ row.courseId }}</code></template>
                <template #cell-actions="{ row }">
                    <Button variant="ghost" :aria-label="'Editar ' + row.title" @click="open(row)">Editar</Button>
                </template>
                <template #empty>
                    <EmptyState icon="BookOpen" title="Nenhum curso cadastrado">
                        Cadastre cursos para que possam ser recomendados aos colaboradores.
                        <template #action><Button variant="primary" icon="Plus" @click="open()">Novo curso</Button></template>
                    </EmptyState>
                </template>
            </DataTable>
        </div>

        <Drawer v-if="form" :title="editing ? 'Editar curso' : 'Novo curso'" :dirty="dirty" :busy="sending" @close="form = null">
            <form id="form-curso" class="form" novalidate @submit.prevent="save">
                <p v-if="failure" class="notice danger" role="alert">{{ failure }}</p>
                <FormField label="Identificador" :error="errors.courseId" v-slot="{ control }"
                           :hint="editing ? 'O identificador não pode ser alterado.' : 'Letras minúsculas, números e hifens. Definitivo após o cadastro.'">
                    <input v-bind="control" v-model="form.courseId" class="input" :disabled="editing" :autofocus="!editing" autocomplete="off">
                </FormField>
                <FormField label="Título" :error="errors.title" v-slot="{ control }">
                    <input v-bind="control" v-model="form.title" class="input" :autofocus="editing" autocomplete="off">
                </FormField>
                <FormField label="XP concedido" :error="errors.xpReward" v-slot="{ control }"
                           :hint="editing ? 'Vale para as próximas conclusões: o XP já concedido não muda.' : 'De 1 a 10.000.'">
                    <input v-bind="control" v-model="form.xpReward" class="input num" inputmode="numeric" autocomplete="off">
                </FormField>
            </form>
            <template #footer="{ close }">
                <Button :disabled="sending" @click="close">Cancelar</Button>
                <Button variant="primary" type="submit" form="form-curso" :loading="sending">{{ editing ? 'Salvar' : 'Cadastrar' }}</Button>
            </template>
        </Drawer>`
};
