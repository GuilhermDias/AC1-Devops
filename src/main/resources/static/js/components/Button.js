import Icon from './Icon.js';

export default {
    components: { Icon },
    props: { variant: String, icon: String, loading: Boolean, type: { type: String, default: 'button' }, disabled: Boolean },
    template: `
        <button class="btn" :class="variant" :type="type" :disabled="loading || disabled" :aria-busy="loading || null">
            <Icon v-if="loading" name="LoaderCircle" class="spin" /><Icon v-else-if="icon" :name="icon" /><slot />
        </button>`
};
