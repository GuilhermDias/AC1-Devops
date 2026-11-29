import Button from './Button.js';
import Icon from './Icon.js';

/** Erro com nova tentativa. inline: aviso compacto, para quando ainda há conteúdo na tela. */
export default {
    components: { Button, Icon },
    props: { error: Object, title: { type: String, default: 'Não foi possível carregar' }, inline: Boolean, loading: Boolean },
    emits: ['retry'],
    template: `
        <div v-if="inline" class="notice danger" role="alert">
            <Icon name="CircleAlert" /><span class="grow">{{ title }}. {{ error.message }}</span>
            <Button :loading="loading" @click="$emit('retry')">Tentar novamente</Button>
        </div>
        <div v-else class="state danger" role="alert">
            <Icon name="CircleAlert" /><h3>{{ title }}</h3><p>{{ error.message }}</p>
            <Button icon="RefreshCw" :loading="loading" @click="$emit('retry')">Tentar novamente</Button>
        </div>`
};
