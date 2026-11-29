import FormField from './FormField.js';

/** Seleção de colaborador, compartilhada por Competências e Recomendações. */
export default {
    components: { FormField },
    props: { modelValue: String, items: Array, error: String, disabled: Boolean },
    emits: ['update:modelValue'],
    template: `
        <FormField label="Colaborador" :error="error" v-slot="{ control }">
            <select v-bind="control" class="input" :value="modelValue" :disabled="disabled"
                    @change="$emit('update:modelValue', $event.target.value)">
                <option value="" disabled>Selecione o colaborador</option>
                <option v-for="c in items" :key="c.id" :value="String(c.id)">{{ c.name }}{{ c.cargo ? ' · ' + c.cargo : '' }} (id {{ c.id }})</option>
            </select>
        </FormField>`
};
