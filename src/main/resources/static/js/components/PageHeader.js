export default {
    props: { title: String, description: String },
    template: `
        <header class="page-header">
            <div><h1 tabindex="-1">{{ title }}</h1><p>{{ description }}</p></div>
            <slot />
        </header>`
};
