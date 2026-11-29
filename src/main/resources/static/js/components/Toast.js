import { reactive } from 'vue';
import Icon from './Icon.js';

const DURATION_MS = 6000;
const toasts = reactive([]);
let sequence = 0;

const dismiss = id => {
    const index = toasts.findIndex(t => t.id === id);
    if (index >= 0) toasts.splice(index, 1);
};

const show = (type, message) => {
    const id = ++sequence;
    toasts.push({ id, type, message });
    setTimeout(() => dismiss(id), DURATION_MS);
};

export const toast = {
    success: message => show('success', message),
    error: message => show('error', message)
};

export default {
    components: { Icon },
    setup: () => ({ toasts, dismiss }),
    template: `
        <div class="toasts" aria-live="polite">
            <div v-for="t in toasts" :key="t.id" class="toast" :class="t.type">
                <Icon :name="t.type === 'success' ? 'CircleCheck' : 'CircleAlert'" />
                <span class="grow">{{ t.message }}</span>
                <button class="btn ghost icon-only" aria-label="Fechar aviso" @click="dismiss(t.id)"><Icon name="X" /></button>
            </div>
        </div>`
};
