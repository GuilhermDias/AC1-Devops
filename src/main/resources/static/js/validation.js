// Espelha as regras dos DTOs do Core, que continua sendo quem decide.
export const required = value => String(value ?? '').trim() ? '' : 'Campo obrigatório.';

const maxLength = (value, max) => String(value).length > max ? `Use no máximo ${max} caracteres.` : '';

export const text = max => value => required(value) || maxLength(value, max);

export const email = value => text(254)(value)
    || (/^[^\s@]+@[^\s@]+$/.test(value) ? '' : 'Informe um e-mail válido, como ana@empresa.com.');

export const integer = (min, max) => value => required(value)
    || (/^\d+$/.test(String(value).trim()) ? '' : 'Informe um número inteiro.')
    || (+value < min || +value > max ? `Informe um valor entre ${min} e ${max}.` : '');

export const courseId = value => text(50)(value)
    || (value === 'eventos' ? 'O identificador "eventos" é reservado.' : '')
    || (/^[a-z0-9]+(-[a-z0-9]+)*$/.test(value) ? '' : 'Use letras minúsculas, números e hifens.');

/** Aplica as regras e devolve só os campos com problema. */
export const validate = (values, rules) => Object.fromEntries(Object.entries(rules)
    .map(([field, rule]) => [field, rule(values[field])])
    .filter(([, message]) => message));
