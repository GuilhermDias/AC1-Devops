import { reactive } from 'vue';

/** Estado de uma consulta. Só a execução mais recente altera o estado, e recarregar mantém os dados na tela. */
export function useAsync(fn) {
    let latest = 0;
    const state = reactive({
        data: null,
        error: null,
        loading: false,
        async run(...args) {
            const current = ++latest;
            state.loading = true;
            try {
                const data = await fn(...args);
                if (current === latest) Object.assign(state, { data, error: null });
            } catch (error) {
                if (current === latest) state.error = error;
            } finally {
                if (current === latest) state.loading = false;
            }
        },
        reset() {
            latest++;
            Object.assign(state, { data: null, error: null, loading: false });
        }
    });
    return state;
}
