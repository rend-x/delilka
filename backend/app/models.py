import re
from typing import Annotated, Literal
from uuid import UUID

from pydantic import BaseModel, ConfigDict, Field, StringConstraints, field_validator, model_validator

Name = Annotated[str, StringConstraints(strip_whitespace=True, min_length=1, pattern=r"^[^\x00]+$")]
Money = Annotated[int, Field(strict=True, gt=0, le=9007199254740991)]


class Input(BaseModel):
    model_config = ConfigDict(extra="forbid")


class Login(Input):
    phone: str
    password: str = Field(min_length=1, repr=False)

    @field_validator("phone")
    @classmethod
    def normalize_phone(cls, phone):
        number = re.sub(r"[()\s-]", "", phone)
        if re.fullmatch(r"8[0-9]{10}", number):
            number = "+7" + number[1:]
        if not re.fullmatch(r"\+?[1-9][0-9]{7,14}", number):
            raise ValueError("Укажите полный номер с кодом страны.")
        return "+" + number.removeprefix("+")


class Register(Login):
    name: Name
    password: str = Field(min_length=8, repr=False)


class Refresh(Input):
    refresh_token: str = Field(min_length=1, repr=False)


class NewMember(Input):
    name: Name


class NewGroup(NewMember):
    currency: Literal["RUB"] = "RUB"


class Contribution(Input):
    member_id: UUID
    amount_minor: Money


class Share(Input):
    member_id: UUID
    amount_minor: int = Field(strict=True, ge=0, le=9007199254740991)
    weight: str | None = Field(default=None, pattern=r"^[0-9]+(\.[0-9]+)?$")

    @field_validator("weight")
    @classmethod
    def positive_weight(cls, value):
        if not value or not re.search("[1-9]", value):
            raise ValueError("Вес должен быть положительным.")
        return value


class ExpenseData(Input):
    title: Name
    amount_minor: Money
    currency: Literal["RUB"] = "RUB"
    split_mode: Literal["equal", "amounts", "weights"]
    contributions: list[Contribution] = Field(min_length=1)
    shares: list[Share] = Field(min_length=1)

    @model_validator(mode="after")
    def check_totals(self):
        for rows in (self.contributions, self.shares):
            if len({r.member_id for r in rows}) != len(rows):
                raise ValueError("Участник указан дважды в одном списке.")
            if sum(r.amount_minor for r in rows) != self.amount_minor:
                raise ValueError("Суммы взносов и долей должны совпадать с ценой.")
        if self.split_mode == "weights" and any(r.weight is None for r in self.shares):
            raise ValueError("Укажите вес каждой доли.")
        return self


class Repayment(Input):
    sender_member_id: UUID
    recipient_member_id: UUID
    amount_minor: Money

    @model_validator(mode="after")
    def distinct_members(self):
        if self.sender_member_id == self.recipient_member_id:
            raise ValueError("Отправитель и получатель должны различаться.")
        return self


class Decision(Input):
    decision: Literal["confirm", "reject"]
