import Icon from './Icon.js';

export default {
    components: { Icon },
    template: `<div class="notice" role="status"><Icon name="TriangleAlert" /><span><slot /></span></div>`
};
