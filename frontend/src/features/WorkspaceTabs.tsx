export default function WorkspaceTabs<T extends string>({ label, items, active, onSelect }: {
  label: string;
  items: readonly { id: T; label: string }[];
  active: T;
  onSelect: (id: T) => void;
}) {
  return <nav className="staff-tabs" aria-label={label}>
    {items.map(item => <button key={item.id} type="button"
      className={active === item.id ? 'selected' : ''}
      aria-current={active === item.id ? 'true' : undefined}
      onClick={() => onSelect(item.id)}>{item.label}</button>)}
  </nav>;
}
