import Button from './Button.js';
import EmptyState from './EmptyState.js';
import ErrorState from './ErrorState.js';
import Icon from './Icon.js';

const PAGE_SIZE = 25;
const normalize = value => String(value ?? '').normalize('NFD').replace(/\p{M}/gu, '').toLowerCase();

const compare = (a, b) => {
    const emptyA = a === null || a === undefined || a === '';
    const emptyB = b === null || b === undefined || b === '';
    if (emptyA || emptyB) return emptyA - emptyB;
    return typeof a === 'number' ? a - b : String(a).localeCompare(String(b), 'pt-BR', { numeric: true });
};

/**
 * Tabela com busca, ordenação e paginação no navegador. columns: { key, label, sortable, align, value? }.
 * Slots: cell-<key> (recebe row) e empty.
 */
export default {
    components: { Button, EmptyState, ErrorState, Icon },
    props: {
        caption: String, columns: Array, rows: Array, rowKey: String, loading: Boolean, error: Object,
        searchLabel: String
    },
    emits: ['retry'],
    data: () => ({ search: '', sortKey: '', descending: false, page: 0 }),
    computed: {
        filtered() {
            const term = normalize(this.search.trim());
            if (!term) return this.rows ?? [];
            return this.rows.filter(row => this.columns.some(c => normalize(this.valueOf(row, c)).includes(term)));
        },
        sorted() {
            const column = this.columns.find(c => c.key === this.sortKey);
            if (!column) return this.filtered;
            const direction = this.descending ? -1 : 1;
            return [...this.filtered].sort((a, b) => direction * compare(this.valueOf(a, column), this.valueOf(b, column)));
        },
        pages() { return Math.max(1, Math.ceil(this.sorted.length / PAGE_SIZE)); },
        currentPage() { return Math.min(this.page, this.pages - 1); },
        visible() { return this.sorted.slice(this.currentPage * PAGE_SIZE, (this.currentPage + 1) * PAGE_SIZE); },
        count() {
            const n = this.filtered.length;
            return n === 1 ? '1 registro' : `${n.toLocaleString('pt-BR')} registros`;
        }
    },
    watch: { search() { this.page = 0; } },
    methods: {
        valueOf: (row, column) => column.value ? column.value(row) : row[column.key],
        sort(column) {
            this.descending = this.sortKey === column.key && !this.descending;
            this.sortKey = column.key;
            this.page = 0;
        },
        ariaSort(column) {
            if (column.key !== this.sortKey) return null;
            return this.descending ? 'descending' : 'ascending';
        },
        sortIcon(column) {
            if (column.key !== this.sortKey) return 'ChevronsUpDown';
            return this.descending ? 'ChevronDown' : 'ChevronUp';
        }
    },
    template: `
        <section class="panel">
            <ErrorState v-if="error && !rows" :error="error" :loading="loading" @retry="$emit('retry')" />
            <slot v-else-if="rows && !rows.length" name="empty" />
            <template v-else>
                <div v-if="searchLabel" class="toolbar">
                    <div class="search">
                        <Icon name="Search" />
                        <input v-model="search" class="input" type="search" :aria-label="searchLabel" :placeholder="searchLabel" :disabled="!rows">
                    </div>
                    <span v-if="rows" class="small muted num" role="status">{{ count }}</span>
                </div>
                <EmptyState v-if="rows && !filtered.length" icon="Search" title="Nenhum resultado">
                    Nenhum registro corresponde a "{{ search }}".
                    <template #action><Button @click="search = ''">Limpar busca</Button></template>
                </EmptyState>
                <div v-else class="table-wrap">
                    <table :aria-busy="!rows">
                        <caption class="sr-only">{{ caption }}</caption>
                        <thead><tr>
                            <th v-for="c in columns" :key="c.key" scope="col" :class="c.align" :aria-sort="ariaSort(c)">
                                <button v-if="c.sortable" @click="sort(c)">{{ c.label }}<Icon :name="sortIcon(c)" /></button>
                                <span v-else :class="{ 'sr-only': c.hideLabel }">{{ c.label }}</span>
                            </th>
                        </tr></thead>
                        <tbody v-if="!rows">
                            <tr v-for="n in 6" :key="n"><td v-for="c in columns" :key="c.key">
                                <div class="skeleton" :style="{ width: 80 - (n % 3) * 15 + '%' }"></div>
                            </td></tr>
                        </tbody>
                        <tbody v-else>
                            <tr v-for="row in visible" :key="row[rowKey]">
                                <td v-for="c in columns" :key="c.key" :class="c.align">
                                    <slot :name="'cell-' + c.key" :row="row">{{ valueOf(row, c) ?? '—' }}</slot>
                                </td>
                            </tr>
                        </tbody>
                    </table>
                </div>
                <div v-if="rows && pages > 1" class="pager">
                    <span class="small muted num">Página {{ currentPage + 1 }} de {{ pages }}</span>
                    <Button :disabled="!currentPage" @click="page = currentPage - 1">Anterior</Button>
                    <Button :disabled="currentPage + 1 >= pages" @click="page = currentPage + 1">Próxima</Button>
                </div>
            </template>
        </section>`
};
