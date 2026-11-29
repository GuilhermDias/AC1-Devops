export default {
    props: { lines: { type: Number, default: 4 } },
    template: `
        <div class="skeleton-list" role="status">
            <span class="sr-only">Carregando</span>
            <div v-for="n in lines" :key="n" class="skeleton" :style="{ width: 100 - (n % 3) * 20 + '%' }"></div>
        </div>`
};
