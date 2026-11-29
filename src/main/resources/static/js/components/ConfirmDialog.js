import Button from './Button.js';

/** Confirmação modal. O <dialog> nativo prende o foco e o devolve ao fechar. */
export default {
    components: { Button },
    props: { title: String, confirmLabel: String, cancelLabel: { type: String, default: 'Cancelar' }, loading: Boolean },
    emits: ['confirm', 'cancel'],
    mounted() { this.$refs.dialog.showModal(); },
    beforeUnmount() { this.$refs.dialog.close(); },
    methods: {
        cancel() { if (!this.loading) this.$emit('cancel'); }
    },
    template: `
        <dialog ref="dialog" class="modal" :aria-label="title" @keydown.esc.prevent.stop="cancel" @cancel.prevent="cancel">
            <h2>{{ title }}</h2>
            <p><slot /></p>
            <div class="drawer-foot">
                <Button :disabled="loading" @click="cancel">{{ cancelLabel }}</Button>
                <Button variant="primary" :loading="loading" @click="$emit('confirm')">{{ confirmLabel }}</Button>
            </div>
        </dialog>`
};
