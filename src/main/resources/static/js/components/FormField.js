let sequence = 0;

/** Label, dica e erro de um campo. O slot recebe os atributos que ligam o controle a eles. */
export default {
    props: { label: String, error: String, hint: String },
    data: () => ({ id: 'campo-' + ++sequence }),
    computed: {
        control() {
            return {
                id: this.id,
                'aria-invalid': this.error ? 'true' : null,
                'aria-describedby': this.error || this.hint ? this.id + '-ajuda' : null
            };
        }
    },
    template: `
        <div class="field">
            <label :for="id">{{ label }}</label>
            <slot :control="control" />
            <p v-if="error" :id="id + '-ajuda'" class="error-text">{{ error }}</p>
            <p v-else-if="hint" :id="id + '-ajuda'" class="small muted">{{ hint }}</p>
        </div>`
};
