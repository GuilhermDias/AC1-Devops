import { api } from '../api.js';
import { absolute, percent, relative } from '../format.js';
import { useAsync } from '../useAsync.js';
import Button from '../components/Button.js';
import ConfirmDialog from '../components/ConfirmDialog.js';
import DataTable from '../components/DataTable.js';
import EmptyState from '../components/EmptyState.js';
import ErrorState from '../components/ErrorState.js';
import PageHeader from '../components/PageHeader.js';
import StatusBadge from '../components/StatusBadge.js';
import { toast } from '../components/Toast.js';

const POLL_MS = 3000;
const CLOCK_MS = 1000;
const ACTIVE = ['PENDENTE', 'EM_ANDAMENTO'];

export default {
    components: { Button, ConfirmDialog, DataTable, EmptyState, ErrorState, PageHeader, StatusBadge },
    setup: () => ({ list: useAsync(api.listarTreinamentos), absolute, percent, relative }),
    data: () => ({
        columns: [
            { key: 'id', label: 'Id', sortable: true, align: 'right' },
            { key: 'versao', label: 'Versão', sortable: true },
            { key: 'status', label: 'Status', sortable: true },
            { key: 'acuracia', label: 'Acurácia', sortable: true, align: 'right', value: row => row.metricas?.acuracia },
            { key: 'solicitadoEm', label: 'Solicitado', sortable: true },
            { key: 'iniciadoEm', label: 'Iniciado', sortable: true },
            { key: 'finalizadoEm', label: 'Finalizado', sortable: true }
        ],
        confirming: false,
        sending: false,
        now: Date.now()
    }),
    created() {
        this.alive = true;
        this.clock = setInterval(() => { this.now = Date.now(); }, CLOCK_MS);
        this.refresh();
    },
    beforeUnmount() {
        this.alive = false;
        clearInterval(this.clock);
        clearTimeout(this.timer);
    },
    methods: {
        /** Recarrega e só agenda a próxima consulta se houver item em curso. */
        async refresh() {
            clearTimeout(this.timer);
            const before = new Map((this.list.data ?? []).map(t => [t.id, t.status]));
            await this.list.run();
            if (!this.alive) return;
            this.now = Date.now();
            (this.list.data ?? []).filter(t => ACTIVE.includes(before.get(t.id))).forEach(t => {
                if (t.status === 'CONCLUIDO') toast.success(`Treinamento ${t.id} concluído.`);
                if (t.status === 'FALHOU') toast.error(`Treinamento ${t.id} falhou.`);
            });
            clearTimeout(this.timer);
            if (this.list.data?.some(t => ACTIVE.includes(t.status))) {
                this.timer = setTimeout(() => this.refresh(), POLL_MS);
            }
        },
        async request() {
            this.sending = true;
            try {
                const created = await api.solicitarTreinamento();
                toast.success(`Treinamento ${created.id} solicitado.`);
            } catch (e) {
                toast.error(e.message);
            } finally {
                this.sending = false;
                this.confirming = false;
            }
            if (this.alive) this.refresh();
        }
    },
    template: `
        <div class="stack">
            <PageHeader title="Treinamentos" description="Retreino do modelo de competências e o andamento de cada pedido.">
                <Button variant="primary" icon="Plus" @click="confirming = true">Solicitar treinamento</Button>
            </PageHeader>
            <ErrorState v-if="list.error && list.data" inline title="A lista pode estar desatualizada"
                        :error="list.error" :loading="list.loading" @retry="refresh" />
            <DataTable caption="Treinamentos" :columns="columns" :rows="list.data" row-key="id" search-label="Buscar treinamento"
                       :loading="list.loading" :error="list.error" @retry="refresh">
                <template #cell-versao="{ row }"><code>{{ row.versao }}</code></template>
                <template #cell-status="{ row }"><StatusBadge :status="row.status" /><p v-if="row.erro" class="error-text">{{ row.erro }}</p></template>
                <template #cell-acuracia="{ row }">{{ row.metricas ? percent(row.metricas.acuracia, 2) : '—' }}</template>
                <template v-for="key in ['solicitadoEm', 'iniciadoEm', 'finalizadoEm']" :key="key" #['cell-'+key]="{ row }">
                    <time v-if="row[key]" class="nowrap" :datetime="row[key]" :title="absolute(row[key])">{{ relative(row[key], now) }}</time>
                    <template v-else>—</template>
                </template>
                <template #empty>
                    <EmptyState icon="Cpu" title="Nenhum treinamento solicitado">
                        Solicite um treinamento para gerar uma nova versão do modelo.
                        <template #action><Button variant="primary" icon="Plus" @click="confirming = true">Solicitar treinamento</Button></template>
                    </EmptyState>
                </template>
            </DataTable>
        </div>
        <ConfirmDialog v-if="confirming" title="Solicitar treinamento?" confirm-label="Solicitar" :loading="sending"
                       @confirm="request" @cancel="confirming = false">
            Ao concluir, o modelo novo passa a classificar as próximas avaliações. Se o worker estiver fora do ar, o pedido fica pendente.
        </ConfirmDialog>`
};
