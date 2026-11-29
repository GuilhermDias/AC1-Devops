import Icon from './Icon.js';

export default {
    components: { Icon },
    props: { title: String, icon: { type: String, default: 'Inbox' } },
    template: `
        <div class="state"><Icon :name="icon" /><h3>{{ title }}</h3><p><slot /></p><slot name="action" /></div>`
};
