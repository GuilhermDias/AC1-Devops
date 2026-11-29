import ConfirmDialog from './ConfirmDialog.js';
import Icon from './Icon.js';

/** Painel lateral. dirty pede confirmação antes de descartar, e busy impede fechar durante o envio. */
export default {
    components: { ConfirmDialog, Icon },
    props: { title: String, dirty: Boolean, busy: Boolean },
    emits: ['close'],
    data: () => ({ confirming: false }),
    mounted() { this.$refs.dialog.showModal(); },
    beforeUnmount() { this.$refs.dialog.close(); },
    methods: {
        requestClose() {
            if (this.busy) return;
            if (this.dirty) this.confirming = true;
            else this.$emit('close');
        }
    },
    template: `
        <dialog ref="dialog" class="drawer" :aria-label="title"
                @keydown.esc.prevent="requestClose" @cancel.prevent="requestClose">
            <header class="panel-head">
                <h2>{{ title }}</h2>
                <button class="btn ghost icon-only" aria-label="Fechar painel" @click="requestClose"><Icon name="X" /></button>
            </header>
            <div class="drawer-body"><slot /></div>
            <footer v-if="$slots.footer" class="drawer-foot"><slot name="footer" :close="requestClose" /></footer>
        </dialog>
        <ConfirmDialog v-if="confirming" title="Descartar alterações?" confirm-label="Descartar"
                       cancel-label="Continuar editando" @cancel="confirming = false" @confirm="$emit('close')">
            O que foi preenchido neste formulário será perdido.
        </ConfirmDialog>`
};
