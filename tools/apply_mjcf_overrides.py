"""Apply project-specific relation and solver overrides to an MJCF export."""

from __future__ import annotations

import argparse
import json
import math
from pathlib import Path
from xml.etree import ElementTree as ET


def _format_scalar(value: object, *, field: str) -> str:
    if isinstance(value, bool):
        return "true" if value else "false"
    if isinstance(value, str):
        return value
    if isinstance(value, (int, float)) and math.isfinite(value):
        return str(value)
    raise ValueError(f"{field} must be a string, boolean, or finite number")


def _format_attribute(value: object, *, field: str) -> str | None:
    if value is None:
        return None
    if isinstance(value, list):
        if not value:
            raise ValueError(f"{field} cannot be an empty array")
        return " ".join(_format_scalar(item, field=field) for item in value)
    return _format_scalar(value, field=field)


def _set_attributes(element: ET.Element, attributes: dict, *, field: str) -> int:
    count = 0
    for attribute, value in attributes.items():
        formatted = _format_attribute(value, field=f"{field}.{attribute}")
        if formatted is None:
            element.attrib.pop(attribute, None)
        else:
            element.set(attribute, formatted)
        count += 1
    return count


def _apply_joint_overrides(root: ET.Element, overrides: dict) -> int:
    worldbody = root.find("worldbody")
    if worldbody is None:
        raise ValueError("MJCF has no worldbody element")

    count = 0
    for name, attributes in overrides.items():
        matches = [
            joint for joint in worldbody.iter("joint") if joint.get("name") == name
        ]
        if len(matches) != 1:
            raise ValueError(
                f"Expected one worldbody joint named {name!r}, found {len(matches)}"
            )
        count += _set_attributes(matches[0], attributes, field=f"joints.{name}")
    return count


def _apply_relationship_overrides(root: ET.Element, overrides: list[dict]) -> int:
    equality = root.find("equality")
    if equality is None and overrides:
        raise ValueError("MJCF has no equality element")

    count = 0
    for override in overrides:
        match = override.get("match", {})
        attributes = override.get("attributes", {})
        joint1 = match.get("joint1")
        joint2 = match.get("joint2")
        if not joint1 or not joint2:
            raise ValueError("Each relationship match requires joint1 and joint2")

        matches = [
            constraint
            for constraint in equality.findall("joint")
            if constraint.get("joint1") == joint1 and constraint.get("joint2") == joint2
        ]
        if len(matches) != 1:
            raise ValueError(
                "Expected one relationship matching "
                f"{joint1!r} to {joint2!r}, found {len(matches)}"
            )

        count += _set_attributes(
            matches[0],
            attributes,
            field=f"relationships[{joint1!r}, {joint2!r}]",
        )
    return count


def apply_overrides(model_path: Path, overrides_path: Path, output_path: Path) -> int:
    with overrides_path.open(encoding="utf-8") as stream:
        overrides = json.load(stream)

    parser = ET.XMLParser(target=ET.TreeBuilder(insert_comments=True))
    tree = ET.parse(model_path, parser=parser)
    root = tree.getroot()

    joint_count = _apply_joint_overrides(root, overrides.get("joints", {}))
    relationship_count = _apply_relationship_overrides(
        root, overrides.get("relationships", [])
    )

    tree.write(output_path, encoding="utf-8", xml_declaration=True)
    return joint_count + relationship_count


def main(argv: list[str] | None = None) -> None:
    project_root = Path(__file__).resolve().parents[1]
    parser = argparse.ArgumentParser(
        description=(
            "Apply relation and solver overrides to an onshape-to-robot MJCF export"
        )
    )
    parser.add_argument(
        "--model",
        type=Path,
        default=project_root / "robot.xml",
        help="Input MJCF path (default: robot.xml in the project root)",
    )
    parser.add_argument(
        "--overrides",
        type=Path,
        default=project_root / "mjcf-overrides.json",
        help="Override configuration path (default: mjcf-overrides.json)",
    )
    parser.add_argument(
        "--output",
        type=Path,
        help="Output MJCF path (defaults to overwriting the input model)",
    )
    args = parser.parse_args(argv)

    output_path = args.output or args.model
    count = apply_overrides(args.model, args.overrides, output_path)
    print(f"Applied {count} MJCF overrides to {output_path}")


if __name__ == "__main__":
    main()
