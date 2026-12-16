// Iconos Material Symbols (estilo "rounded") incluidos en el build: no dependen de internet al ejecutar.
import add from '@material-symbols/svg-400/rounded/add.svg?raw';
import arrowBack from '@material-symbols/svg-400/rounded/arrow_back.svg?raw';
import calendarMonth from '@material-symbols/svg-400/rounded/calendar_month.svg?raw';
import close from '@material-symbols/svg-400/rounded/close.svg?raw';
import contentCut from '@material-symbols/svg-400/rounded/content_cut.svg?raw';
import eventAvailable from '@material-symbols/svg-400/rounded/event_available.svg?raw';
import face from '@material-symbols/svg-400/rounded/face.svg?raw';
import group from '@material-symbols/svg-400/rounded/group.svg?raw';
import home from '@material-symbols/svg-400/rounded/home.svg?raw';
import inventory from '@material-symbols/svg-400/rounded/inventory_2.svg?raw';
import manageAccounts from '@material-symbols/svg-400/rounded/manage_accounts.svg?raw';
import menu from '@material-symbols/svg-400/rounded/menu.svg?raw';
import person from '@material-symbols/svg-400/rounded/person.svg?raw';
import warning from '@material-symbols/svg-400/rounded/warning.svg?raw';

const ICONOS = {
  add,
  arrow_back: arrowBack,
  calendar_month: calendarMonth,
  close,
  content_cut: contentCut,
  event_available: eventAvailable,
  face,
  group,
  home,
  inventory_2: inventory,
  manage_accounts: manageAccounts,
  menu,
  person,
  warning,
};

// Hereda el color y el tamaño del texto que lo rodea. Es decorativo: el texto o aria-label vecino lo describe.
export default function Icono({ nombre, className = '' }) {
  return <span className={`icono ${className}`} aria-hidden="true" dangerouslySetInnerHTML={{ __html: ICONOS[nombre] }} />;
}
