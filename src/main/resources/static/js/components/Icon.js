import { h } from 'vue';
import Users from 'lucide/users.js';
import BookOpen from 'lucide/book-open.js';
import Gauge from 'lucide/gauge.js';
import Lightbulb from 'lucide/lightbulb.js';
import Cpu from 'lucide/cpu.js';
import GraduationCap from 'lucide/graduation-cap.js';
import Plus from 'lucide/plus.js';
import Search from 'lucide/search.js';
import X from 'lucide/x.js';
import ChevronUp from 'lucide/chevron-up.js';
import ChevronDown from 'lucide/chevron-down.js';
import ChevronsUpDown from 'lucide/chevrons-up-down.js';
import TriangleAlert from 'lucide/triangle-alert.js';
import CircleAlert from 'lucide/circle-alert.js';
import CircleCheck from 'lucide/circle-check.js';
import CircleX from 'lucide/circle-x.js';
import Clock from 'lucide/clock.js';
import RefreshCw from 'lucide/refresh-cw.js';
import FileText from 'lucide/file-text.js';
import Inbox from 'lucide/inbox.js';
import LoaderCircle from 'lucide/loader-circle.js';

const ICONS = {
    Users, BookOpen, Gauge, Lightbulb, Cpu, GraduationCap, Plus, Search, X, ChevronUp, ChevronDown, ChevronsUpDown,
    TriangleAlert, CircleAlert, CircleCheck, CircleX, Clock, RefreshCw, FileText, Inbox, LoaderCircle
};

/** Ícone Lucide de 16px e traço 1.5. Decorativo: quem precisa de nome acessível é o controle que o contém. */
const Icon = ({ name }) => {
    const [tag, attrs, children] = ICONS[name];
    return h(tag, { ...attrs, width: 16, height: 16, 'stroke-width': 1.5, class: 'icon', 'aria-hidden': 'true' },
        children.map(([child, childAttrs]) => h(child, childAttrs)));
};
Icon.props = ['name'];
export default Icon;
