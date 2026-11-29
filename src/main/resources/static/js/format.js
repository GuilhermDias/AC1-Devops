const DATE_TIME = new Intl.DateTimeFormat('pt-BR', { dateStyle: 'short', timeStyle: 'medium' });

export const absolute = iso => DATE_TIME.format(new Date(iso));

export function relative(iso, now = Date.now()) {
    const seconds = Math.max(0, Math.round((now - new Date(iso)) / 1000));
    if (seconds < 10) return 'agora';
    if (seconds < 60) return `há ${seconds} s`;
    const minutes = Math.floor(seconds / 60);
    if (minutes < 60) return `há ${minutes} min`;
    const hours = Math.floor(minutes / 60);
    if (hours < 24) return `há ${hours} h`;
    const days = Math.floor(hours / 24);
    return days === 1 ? 'há 1 dia' : `há ${days} dias`;
}

export const percent = (value, digits = 1) =>
    value.toLocaleString('pt-BR', { style: 'percent', minimumFractionDigits: digits, maximumFractionDigits: digits });

export const duration = ms => ms < 1000
    ? `${Math.round(ms)} ms`
    : `${(ms / 1000).toLocaleString('pt-BR', { maximumFractionDigits: 1 })} s`;

export const NIVEIS = { BASICO: 'Básico', INTERMEDIARIO: 'Intermediário', AVANCADO: 'Avançado' };
export const FAIXAS = { BRONZE: 'Bronze', PRATA: 'Prata', OURO: 'Ouro', DIAMANTE: 'Diamante' };
