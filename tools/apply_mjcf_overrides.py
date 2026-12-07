"""Apply project-specific solver settings to an onshape-to-robot MJCF export."""

from __future__ import annotations

import argparse
import json
import math
from pathlib import Path
from xml.etree import ElementTree as ET

JOINT_ATTRIBUTES = {"solreflimit", "solimplimit"}
EQUALITY_ATTRIBUTES = {"solref", "solimp"}


def _format_vector(value: object, *, field: str) -> str:
    if not isinstance(value, list) or not value:
        raise ValueError(f"{field} must be a non-empty array of numbers")
    if any(
        not isinstance(item, (int, float))
        or isinstance(item, bool)
        or not math.isfinite(item)
        for item in value
    ):
        raise ValueError(f"{field} must contain only finite numbers")
    return " ".join(str(item) for item in value)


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
        for attribute, value in attributes.items():
            if attribute not in JOINT_ATTRIBUTES:
                raise ValueError(f"Unsupported joint override attribute: {attribute}")
            matches[0].set(
                attribute,
                _format_vector(value, field=f"joints.{name}.{attribute}"),
            )
            count += 1
    return count


def _apply_equality_overrides(root: ET.Element, overrides: list[dict]) -> int:
    equality = root.find("equality")
    if equality is None and overrides:
        raise ValueError("MJCF has no equality element")

    count = 0
    for override in overrides:
        joint1 = override.get("joint1")
        joint2 = override.get("joint2")
        if not joint1 or not joint2:
            raise ValueError("Each equality override requires joint1 and joint2")

        matches = [
            constraint
            for constraint in equality.findall("joint")
            if constraint.get("joint1") == joint1 and constraint.get("joint2") == joint2
        ]
        if len(matches) != 1:
            raise ValueError(
                "Expected one equality relating "
                f"{joint1!r} to {joint2!r}, found {len(matches)}"
            )

        for attribute, value in override.items():
            if attribute in {"joint1", "joint2"}:
                continue
            if attribute not in EQUALITY_ATTRIBUTES:
                raise ValueError(
                    f"Unsupported equality override attribute: {attribute}"
                )
            matches[0].set(
                attribute,
                _format_vector(
                    value,
                    field=f"equalities[{joint1!r}, {joint2!r}].{attribute}",
                ),
            )
            count += 1
    return count


def apply_overrides(model_path: Path, overrides_path: Path, output_path: Path) -> int:
    with overrides_path.open(encoding="utf-8") as stream:
        overrides = json.load(stream)

    parser = ET.XMLParser(target=ET.TreeBuilder(insert_comments=True))
    tree = ET.parse(model_path, parser=parser)
    root = tree.getroot()

    joint_count = _apply_joint_overrides(root, overrides.get("joints", {}))
    equality_count = _apply_equality_overrides(root, overrides.get("equalities", []))

    tree.write(output_path, encoding="utf-8", xml_declaration=True)
    return joint_count + equality_count


def main(argv: list[str] | None = None) -> None:
    project_root = Path(__file__).resolve().parents[1]
    parser = argparse.ArgumentParser(
        description="Apply solver overrides to an onshape-to-robot MJCF export"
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
    print(f"Applied {count} solver overrides to {output_path}")


if __name__ == "__main__":
    main()
