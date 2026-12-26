import { hourText } from "../utils/dates";
import { pickHour, type SlotRange } from "./slots";
import "./SlotPicker.css";

interface SlotPickerProps {
    label: string;
    hours: number[];
    isFree: (hour: number) => boolean;
    value: SlotRange | null;
    onChange: (range: SlotRange | null) => void;
    maxHours: number;
}

/** Les heures de la journée ; les heures prises ou passées sont barrées. */
export default function SlotPicker({ label, hours, isFree, value, onChange, maxHours }: SlotPickerProps) {
    return (
        <div className="slots" role="group" aria-label={label}>
            {hours.map((hour) => {
                const free = isFree(hour);
                const selected = free && value !== null && hour >= value.start && hour < value.end;
                return (
                    <button
                        key={hour}
                        type="button"
                        className={`slot${selected ? " selected" : ""}`}
                        disabled={!free}
                        aria-pressed={free ? selected : undefined}
                        aria-label={free ? hourText(hour) : `${hourText(hour)}, non disponible`}
                        onClick={() => onChange(pickHour(value, hour, maxHours, isFree))}
                    >
                        {hourText(hour)}
                    </button>
                );
            })}
        </div>
    );
}
